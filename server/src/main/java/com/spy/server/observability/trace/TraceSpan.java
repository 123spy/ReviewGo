package com.spy.server.observability.trace;

import lombok.Getter;

import java.time.OffsetDateTime;

@Getter
public final class TraceSpan implements AutoCloseable {

    private static final TraceSpan NOOP = new TraceSpan();

    private final TraceRecorder recorder;
    private final String eventType;
    private final String component;
    private final String operation;
    private final String traceId;
    private final String spanId;
    private final String parentSpanId;
    private final OffsetDateTime startedAt;
    private final long startedAtNanos;
    private final boolean noop;

    private String status;
    private String httpMethod;
    private String route;
    private Integer httpStatus;
    private String messageId;
    private String destination;
    private Long queueWaitMs;
    private String errorType;
    private String errorMessage;
    private boolean closed;

    TraceSpan(
            TraceRecorder recorder,
            String eventType,
            String component,
            String operation,
            String traceId,
            String spanId,
            String parentSpanId,
            OffsetDateTime startedAt,
            long startedAtNanos,
            boolean noop) {
        this.recorder = recorder;
        this.eventType = eventType;
        this.component = component;
        this.operation = operation;
        this.traceId = traceId;
        this.spanId = spanId;
        this.parentSpanId = parentSpanId;
        this.startedAt = startedAt;
        this.startedAtNanos = startedAtNanos;
        this.noop = noop;
    }

    private TraceSpan() {
        this(null, null, null, null, null, null, null, null, 0L, true);
    }

    public static TraceSpan noop() {
        return NOOP;
    }

    public TraceSpan http(String method, String route, int statusCode) {
        if (!noop) {
            this.httpMethod = method;
            this.route = route;
            this.httpStatus = statusCode;
        }
        return this;
    }

    public TraceSpan messaging(String messageId, String destination, Long queueWaitMs) {
        if (!noop) {
            this.messageId = messageId;
            this.destination = destination;
            this.queueWaitMs = queueWaitMs;
        }
        return this;
    }

    public TraceSpan success() {
        if (!noop) {
            this.status = "SUCCESS";
        }
        return this;
    }

    public TraceSpan failure(Throwable throwable) {
        if (!noop) {
            this.status = "FAILED";
            if (throwable != null) {
                this.errorType = throwable.getClass().getSimpleName();
                this.errorMessage = throwable.getMessage();
            }
        }
        return this;
    }

    public TraceSpan failure(String errorType, String errorMessage) {
        if (!noop) {
            this.status = "FAILED";
            this.errorType = errorType;
            this.errorMessage = errorMessage;
        }
        return this;
    }

    @Override
    public void close() {
        if (noop || closed) {
            return;
        }
        closed = true;
        recorder.finish(this);
    }
}
