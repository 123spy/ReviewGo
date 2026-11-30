package com.spy.server.observability.messaging;

import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.observability.trace.TraceIds;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSampler;
import com.spy.server.observability.trace.TraceSpan;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MqTraceSupport {

    private final TraceMessagePropagator propagator;

    private final TraceRecorder traceRecorder;

    private final TraceSampler traceSampler;

    public TraceSpan startConsumer(Message message, String destination) {
        String traceId = propagator.traceId(message.getMessageProperties());
        if (traceId == null || traceId.isBlank()) {
            traceId = TraceIds.nextTraceId();
        }
        String parentSpanId = propagator.parentSpanId(message.getMessageProperties());
        TraceContextHolder.start(
                traceId,
                parentSpanId,
                traceSampler.shouldSample(traceId),
                traceSampler.successSampleWeight()
        );

        Long publishedAt = propagator.publishedAt(message.getMessageProperties());
        Long queueWaitMs = publishedAt == null ? null : Math.max(0L, System.currentTimeMillis() - publishedAt);
        return traceRecorder
                .startSpan("MQ_CONSUME", "RABBITMQ", "consume " + destination)
                .messaging(message.getMessageProperties().getMessageId(), destination, queueWaitMs);
    }

    public void finishConsumer(TraceSpan span) {
        try {
            if (span != null) {
                span.close();
            }
        } finally {
            TraceContextHolder.clear();
        }
    }
}
