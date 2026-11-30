package com.spy.server.mq.producer;

import com.spy.server.mq.config.CouponOrderMqConfig;
import com.spy.server.mq.model.CouponOrderEvent;
import com.spy.server.observability.messaging.TraceMessagePropagator;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSpan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class CouponOrderEventProducer {

    private final RabbitTemplate rabbitTemplate;

    private final TraceRecorder traceRecorder;

    private final TraceMessagePropagator traceMessagePropagator;

    public void sendCouponOrderSuccessEvent(CouponOrderEvent event) {
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());

        try (TraceSpan span = traceRecorder
                .startSpan("MQ_PUBLISH", "RABBITMQ", "publish coupon.order.queue")
                .messaging(correlationData.getId(), CouponOrderMqConfig.COUPON_ORDER_ROUTING_KEY, null)) {
            try {
                rabbitTemplate.convertAndSend(
                        CouponOrderMqConfig.COUPON_ORDER_EXCHANGE,
                        CouponOrderMqConfig.COUPON_ORDER_ROUTING_KEY,
                        event,
                        message -> {
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            message.getMessageProperties().setMessageId(correlationData.getId());
                            traceMessagePropagator.inject(message.getMessageProperties(), span);
                            return message;
                        },
                        correlationData
                );
                span.success();
            } catch (RuntimeException exception) {
                span.failure(exception);
                throw exception;
            }
        }

        log.info("发送抢购完成消息成功：优惠券ID={}，用户ID={}", event.getCouponId(), event.getUserId());
    }

    public void sendRetryQueue(CouponOrderEvent newEvent) {
        int retryRound = newEvent.getRetryCount();
        String retryRoutingKey = CouponOrderMqConfig.retryRoutingKey(retryRound);
        int delayMs = CouponOrderMqConfig.retryDelayMs(retryRound);
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());

        try (TraceSpan span = traceRecorder
                .startSpan("MQ_PUBLISH", "RABBITMQ", "publish coupon.order.retry.queue round " + retryRound)
                .messaging(correlationData.getId(), retryRoutingKey, null)) {
            try {
                rabbitTemplate.convertAndSend(
                        CouponOrderMqConfig.COUPON_ORDER_RETRY_EXCHANGE,
                        retryRoutingKey,
                        newEvent,
                        message -> {
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            message.getMessageProperties().setMessageId(correlationData.getId());
                            traceMessagePropagator.inject(message.getMessageProperties(), span);
                            return message;
                        },
                        correlationData
                );
                span.success();
            } catch (RuntimeException exception) {
                span.failure(exception);
                throw exception;
            }
        }

        log.info("发送订单重试消息成功：优惠券ID={}，用户ID={}，重试轮次={}，延迟={}ms",
                newEvent.getCouponId(), newEvent.getUserId(), retryRound, delayMs);
    }
}
