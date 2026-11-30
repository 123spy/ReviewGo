package com.spy.server.observability;

import com.spy.server.observability.config.ObservabilityProperties;
import com.spy.server.observability.model.TraceEvent;
import com.spy.server.observability.messaging.MqTraceSupport;
import com.spy.server.observability.messaging.TraceMessagePropagator;
import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.observability.trace.TraceEventWriter;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSampler;
import com.spy.server.observability.trace.TraceSpan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class TraceRecorderTest {

    private final TraceEventWriter writer = mock(TraceEventWriter.class);
    private final ObservabilityProperties properties = new ObservabilityProperties();
    private final TraceRecorder recorder = new TraceRecorder(writer, properties);

    @AfterEach
    void tearDown() {
        TraceContextHolder.clear();
    }

    @Test
    void shouldKeepParentChildRelationshipAndFailureState() {
        TraceContextHolder.start("trace-test");

        try (TraceSpan root = recorder.startSpan("HTTP", "HTTP", "GET /shop/get/vo")) {
            root.http("GET", "/shop/get/vo", 200).success();
            try (TraceSpan redis = recorder.startSpan("COMPONENT_CALL", "REDIS", "GET shop detail cache")) {
                redis.failure(new IllegalStateException("redis unavailable"));
            }
        }

        ArgumentCaptor<TraceEvent> captor = ArgumentCaptor.forClass(TraceEvent.class);
        verify(writer, times(2)).write(captor.capture());

        TraceEvent redisEvent = captor.getAllValues().get(0);
        TraceEvent httpEvent = captor.getAllValues().get(1);
        assertThat(redisEvent.getTraceId()).isEqualTo("trace-test");
        assertThat(redisEvent.getParentSpanId()).isEqualTo(httpEvent.getSpanId());
        assertThat(redisEvent.getStatus()).isEqualTo("FAILED");
        assertThat(redisEvent.getErrorType()).isEqualTo("IllegalStateException");
        assertThat(httpEvent.getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void shouldSkipEventsWhenObservabilityIsDisabled() {
        properties.setEnabled(false);
        TraceContextHolder.start("trace-disabled");

        try (TraceSpan span = recorder.startSpan("HTTP", "HTTP", "GET /disabled")) {
            span.success();
        }

        verify(writer, times(0)).write(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldPropagateTraceAcrossRabbitMqHeaders() {
        properties.getSampling().setSuccessPercentage(100);
        TraceMessagePropagator propagator = new TraceMessagePropagator();
        TraceSampler sampler = new TraceSampler(properties);
        MqTraceSupport mqTraceSupport = new MqTraceSupport(propagator, recorder, sampler);
        MessageProperties messageProperties = new MessageProperties();
        messageProperties.setMessageId("message-1");

        TraceContextHolder.start("trace-mq", null, sampler.shouldSample("trace-mq"));
        try (TraceSpan producer = recorder.startSpan("MQ_PUBLISH", "RABBITMQ", "publish test.queue")) {
            propagator.inject(messageProperties, producer);
            producer.success();
        }
        TraceContextHolder.clear();

        TraceSpan consumer = mqTraceSupport.startConsumer(new Message(new byte[0], messageProperties), "test.queue");
        consumer.success();
        mqTraceSupport.finishConsumer(consumer);

        ArgumentCaptor<TraceEvent> captor = ArgumentCaptor.forClass(TraceEvent.class);
        verify(writer, times(2)).write(captor.capture());
        TraceEvent producerEvent = captor.getAllValues().get(0);
        TraceEvent consumerEvent = captor.getAllValues().get(1);
        assertThat(consumerEvent.getTraceId()).isEqualTo("trace-mq");
        assertThat(consumerEvent.getParentSpanId()).isEqualTo(producerEvent.getSpanId());
        assertThat(consumerEvent.getMessageId()).isEqualTo("message-1");
        assertThat(consumerEvent.getQueueWaitMs()).isNotNegative();
        assertThat(TraceContextHolder.isActive()).isFalse();
    }
}
