package com.spy.server.mq;

import com.rabbitmq.client.Channel;
import com.spy.server.mq.consumer.CouponOrderConsumer;
import com.spy.server.mq.model.CouponOrderEvent;
import com.spy.server.mq.producer.CouponOrderEventProducer;
import com.spy.server.mq.service.CouponOrderRetryPolicy;
import com.spy.server.mq.service.MqConsumeRecordService;
import com.spy.server.observability.messaging.MqTraceSupport;
import com.spy.server.observability.trace.TraceSpan;
import com.spy.server.service.CouponOrderService;
import com.spy.server.service.CouponService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CouponOrderConsumerTest {

    private final MqTraceSupport traceSupport = mock(MqTraceSupport.class);
    private final CouponOrderEventProducer producer = mock(CouponOrderEventProducer.class);
    private final MqConsumeRecordService consumeRecordService = mock(MqConsumeRecordService.class);
    private final CouponService couponService = mock(CouponService.class);
    private final CouponOrderService couponOrderService = mock(CouponOrderService.class);
    private final Channel channel = mock(Channel.class);
    private final TraceSpan span = mock(TraceSpan.class);

    private CouponOrderConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new CouponOrderConsumer(traceSupport, new CouponOrderRetryPolicy());
        ReflectionTestUtils.setField(consumer, "couponOrderEventProducer", producer);
        ReflectionTestUtils.setField(consumer, "consumeRecordService", consumeRecordService);
        ReflectionTestUtils.setField(consumer, "couponService", couponService);
        ReflectionTestUtils.setField(consumer, "couponOrderService", couponOrderService);
        when(traceSupport.startConsumer(any(), anyString())).thenReturn(span);
    }

    @Test
    void shouldSendInvalidFieldMessageDirectlyToDeadLetterQueue() throws Exception {
        CouponOrderEvent event = new CouponOrderEvent();
        event.setRetryCount(0);

        consumer.handle(event, message("invalid-message", 11L), channel);

        verify(channel).basicNack(11L, false, false);
        verify(producer, never()).sendRetryQueue(any());
    }

    @Test
    void shouldScheduleTransientFailureForNextRetryRound() throws Exception {
        CouponOrderEvent event = validEvent(0);
        when(consumeRecordService.tryInsert("transient-message", "COUPON_ORDER")).thenReturn(true);
        when(couponService.getById(1L)).thenThrow(new RuntimeException("database connection timed out"));

        consumer.handle(event, message("transient-message", 12L), channel);

        ArgumentCaptor<CouponOrderEvent> captor = ArgumentCaptor.forClass(CouponOrderEvent.class);
        verify(producer).sendRetryQueue(captor.capture());
        assertThat(captor.getValue().getRetryCount()).isEqualTo(1);
        verify(channel).basicAck(12L, false);
        verify(channel, never()).basicNack(12L, false, false);
    }

    @Test
    void shouldDeadLetterTransientFailureAfterFifthRetry() throws Exception {
        CouponOrderEvent event = validEvent(5);
        when(consumeRecordService.tryInsert("max-retry-message", "COUPON_ORDER")).thenReturn(true);
        when(couponService.getById(1L)).thenThrow(new RuntimeException("database connection timed out"));

        consumer.handle(event, message("max-retry-message", 13L), channel);

        verify(channel).basicNack(13L, false, false);
        verify(producer, never()).sendRetryQueue(any());
    }

    private CouponOrderEvent validEvent(int retryCount) {
        CouponOrderEvent event = new CouponOrderEvent();
        event.setCouponId(1L);
        event.setUserId(2L);
        event.setRetryCount(retryCount);
        return event;
    }

    private Message message(String messageId, long deliveryTag) {
        MessageProperties properties = new MessageProperties();
        properties.setMessageId(messageId);
        properties.setDeliveryTag(deliveryTag);
        return new Message(new byte[0], properties);
    }
}
