package com.spy.server.observability.trace;

import com.spy.server.observability.config.ObservabilityProperties;
import com.spy.server.observability.model.TraceEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
public class TraceRecorder {

    private static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    private final TraceEventWriter eventWriter;

    private final ObservabilityProperties properties;

    public TraceSpan startSpan(String eventType, String component, String operation) {
        if (!properties.isEnabled() || !TraceContextHolder.isActive()) {
            return TraceSpan.noop();
        }

        String traceId = TraceContextHolder.traceId();
        String parentSpanId = TraceContextHolder.currentSpanId();
        String spanId = TraceIds.nextSpanId();
        TraceContextHolder.pushSpan(spanId);

        return new TraceSpan(
                this,
                eventType,
                component,
                operation,
                traceId,
                spanId,
                parentSpanId,
                OffsetDateTime.now(ZoneId.systemDefault()),
                System.nanoTime(),
                false
        );
    }

    public <T> T record(String component, String operation, Supplier<T> action) {
        try (TraceSpan span = startSpan("COMPONENT_CALL", component, operation)) {
            try {
                T result = action.get();
                span.success();
                return result;
            } catch (RuntimeException exception) {
                span.failure(exception);
                throw exception;
            }
        }
    }

    public void record(String component, String operation, Runnable action) {
        record(component, operation, () -> {
            action.run();
            return null;
        });
    }

    void finish(TraceSpan span) {
        if (span.isNoop()) {
            return;
        }

        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - span.getStartedAtNanos());
        TraceEvent event = TraceEvent.builder()
                .timestamp(span.getStartedAt().toString())
                .serviceName(properties.getServiceName())
                .environment(properties.getEnvironment())
                .eventType(span.getEventType())
                .traceId(span.getTraceId())
                .spanId(span.getSpanId())
                .parentSpanId(span.getParentSpanId())
                .component(span.getComponent())
                .operation(span.getOperation())
                .status(span.getStatus() == null ? "SUCCESS" : span.getStatus())
                .durationMs(durationMs)
                .httpMethod(span.getHttpMethod())
                .route(span.getRoute())
                .httpStatus(span.getHttpStatus())
                .messageId(span.getMessageId())
                .destination(span.getDestination())
                .queueWaitMs(span.getQueueWaitMs())
                .errorType(span.getErrorType())
                .errorMessage(truncate(span.getErrorMessage()))
                .build();

        TraceContextHolder.addEvent(event);
        TraceContextHolder.popSpan(span.getSpanId());
        if (TraceContextHolder.isTraceComplete()) {
            TraceContextHolder.drainEventsForWrite().forEach(eventWriter::write);
        }
    }

    private String truncate(String value) {
        if (value == null || value.length() <= MAX_ERROR_MESSAGE_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_ERROR_MESSAGE_LENGTH);
    }
}
