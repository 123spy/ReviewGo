package com.spy.server.mq.consumer;

import com.rabbitmq.client.Channel;
import com.spy.server.model.domain.Shop;
import com.spy.server.mq.model.ShopRatingChangedEvent;
import com.spy.server.observability.messaging.MqTraceSupport;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSpan;
import com.spy.server.service.ShopService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShopRatingChangedConsumer {

    private final StringRedisTemplate stringRedisTemplate;

    private final ShopService shopService;

    private final MqTraceSupport mqTraceSupport;

    private final TraceRecorder traceRecorder;

    @RabbitListener(queues = "shop.rating.queue")
    public void handle(ShopRatingChangedEvent event, Message message, Channel channel) throws Exception {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        TraceSpan consumeSpan = mqTraceSupport.startConsumer(message, "shop.rating.queue");

        try {
            Long shopId = event.getShopId();

            String shopDetailKey = "dianping:shop:get:vo:" + shopId;
            traceRecorder.record(
                    "REDIS", "DEL shop detail cache after rating change",
                    () -> stringRedisTemplate.delete(shopDetailKey)
            );

            Shop shop = shopService.getById(shopId);
            if(shop != null && shop.getAvgScore() != null) {
                traceRecorder.record(
                        "REDIS", "ZSET update shop rating ranking",
                        () -> stringRedisTemplate.opsForZSet().add(
                                "ranking:shop:rating", shopId.toString(), shop.getAvgScore().doubleValue()
                        )
                );
            }

            channel.basicAck(deliveryTag, false);
            consumeSpan.success();
            log.info("消费评分变更消息成功：店铺ID={}", shopId);
        } catch (Exception e) {
            consumeSpan.failure(e);
            log.error("消费评分变更消息失败", e);
            channel.basicNack(deliveryTag, false, false);
        } finally {
            mqTraceSupport.finishConsumer(consumeSpan);
        }
    }
}
