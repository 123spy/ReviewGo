package com.spy.server.mq.consumer;

import cn.hutool.core.lang.UUID;
import com.rabbitmq.client.Channel;
import com.spy.server.common.ErrorCode;
import com.spy.server.exception.BusinessException;
import com.spy.server.model.domain.Coupon;
import com.spy.server.model.domain.CouponOrder;
import com.spy.server.mq.config.CouponOrderMqConfig;
import com.spy.server.mq.model.CouponOrderEvent;
import com.spy.server.mq.producer.CouponOrderEventProducer;
import com.spy.server.mq.service.CouponOrderRetryPolicy;
import com.spy.server.mq.service.MqConsumeRecordService;
import com.spy.server.observability.messaging.MqTraceSupport;
import com.spy.server.observability.trace.TraceSpan;
import com.spy.server.service.CouponOrderService;
import com.spy.server.service.CouponService;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Slf4j
@Component
@RequiredArgsConstructor
public class CouponOrderConsumer {

    private final MqTraceSupport mqTraceSupport;

    private final CouponOrderRetryPolicy retryPolicy;

    @Resource
    private CouponOrderService couponOrderService;

    @Resource
    private CouponService couponService;

    @Resource
    private MqConsumeRecordService consumeRecordService;

    @Resource
    private CouponOrderEventProducer couponOrderEventProducer;

    // event是处理的业务数据，message是rabbitmq附加的消息数据
    @RabbitListener(queues = "coupon.order.queue")
    public void handle(CouponOrderEvent event, Message message, Channel channel) throws Exception {
        TraceSpan consumeSpan = mqTraceSupport.startConsumer(message, "coupon.order.queue");
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        String msgId = message.getMessageProperties().getMessageId();
        String bizType = "COUPON_ORDER";
        int retryCount = event == null ? 0 : event.getRetryCount();

        try {
            log.info("订单创建消息到达消费者：投递标签={}，消息ID={}", deliveryTag, msgId);
            try {
                validateEvent(event, msgId, retryCount);

                boolean firstConsume = consumeRecordService.tryInsert(msgId, bizType);
                if (!firstConsume) {
                    log.warn("订单创建消息重复消费，直接确认：消息ID={}", msgId);
                    channel.basicAck(deliveryTag, false);
                    consumeSpan.success();
                    return;
                }
                Long couponId = event.getCouponId();
                Long userId = event.getUserId();

                Coupon coupon = couponService.getById(couponId);
                if (coupon == null) {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "优惠券不存在");
                }

                boolean updateRes = couponService.deductStock(couponId);
                if (!updateRes) {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "库存更新失败");
                }

                CouponOrder couponOrder = new CouponOrder();
                couponOrder.setOrderNo(UUID.randomUUID().toString());
                couponOrder.setUserId(userId);
                couponOrder.setShopId(coupon.getShopId());
                couponOrder.setCouponId(couponId);
                couponOrder.setTotalAmount(coupon.getDiscountPrice());
                couponOrder.setPayType(null);
                couponOrder.setPayAmount(BigDecimal.ZERO);
                couponOrder.setStatus(0);
                couponOrder.setPayTime(null);
                couponOrder.setCancelTime(null);
                couponOrder.setFinishTime(null);

                boolean result = couponOrderService.save(couponOrder);
                if (!result) {
                    throw new BusinessException(ErrorCode.OPERATION_ERROR, "保存失败");
                }

                consumeRecordService.markSuccess(msgId, bizType);
                channel.basicAck(deliveryTag, false);
                consumeSpan.success();
                log.info("订单创建消息消费成功：优惠券ID={}，用户ID={}", couponId, userId);
            } catch (Exception exception) {
                consumeSpan.failure(exception);
                markFailSafely(msgId, bizType);
                handleFailure(event, channel, deliveryTag, msgId, retryCount, exception);
            }
        } catch (Exception exception) {
            consumeSpan.failure(exception);
            throw exception;
        } finally {
            mqTraceSupport.finishConsumer(consumeSpan);
        }
    }

    private void validateEvent(CouponOrderEvent event, String msgId, int retryCount) {
        if (event == null || event.getCouponId() == null || event.getCouponId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "订单消息字段不正确：couponId 非法");
        }
        if (msgId == null || msgId.isBlank()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "订单创建消息缺少消息ID");
        }
        if (retryCount < 0 || retryCount > CouponOrderMqConfig.MAX_RETRY_COUNT) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "订单消息字段不正确：retryCount 非法");
        }
    }

    private void handleFailure(
            CouponOrderEvent event,
            Channel channel,
            long deliveryTag,
            String msgId,
            int retryCount,
            Exception exception) throws Exception {
        if (!retryPolicy.isRetryable(exception)) {
            log.error("订单消息发生不可重试异常，直接进入死信队列并等待管理员处理：消息ID={}，重试次数={}，异常类型={}，原因={}",
                    msgId, retryCount, exception.getClass().getSimpleName(), exception.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!retryPolicy.canRetry(retryCount)) {
            log.error("订单消息已达到最大重试次数，进入死信队列并等待管理员处理：消息ID={}，最大重试次数={}，原因={}",
                    msgId, CouponOrderMqConfig.MAX_RETRY_COUNT,
                    exception.getMessage(), exception);
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        CouponOrderEvent retryEvent = new CouponOrderEvent();
        BeanUtils.copyProperties(event, retryEvent);
        int nextRetryRound = retryCount + 1;
        retryEvent.setRetryCount(nextRetryRound);
        couponOrderEventProducer.sendRetryQueue(retryEvent);
        channel.basicAck(deliveryTag, false);
        log.warn("订单消息暂时性异常，已进入延迟重试队列：消息ID={}，重试轮次={}，等待={}ms，原因={}",
                msgId,
                nextRetryRound,
                CouponOrderMqConfig.retryDelayMs(nextRetryRound),
                exception.getMessage());
    }

    private void markFailSafely(String msgId, String bizType) {
        if (msgId == null || msgId.isBlank()) {
            return;
        }
        try {
            consumeRecordService.markFail(msgId, bizType);
        } catch (Exception exception) {
            log.warn("更新消息失败记录时发生异常，将继续执行重试或死信策略：消息ID={}", msgId, exception);
        }
    }
}
