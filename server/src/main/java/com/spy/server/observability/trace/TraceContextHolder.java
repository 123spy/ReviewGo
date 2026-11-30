package com.spy.server.observability.trace;

import com.spy.server.observability.model.TraceEvent;
import org.slf4j.MDC;

import java.util.List;

public final class TraceContextHolder {

    private static final String TRACE_ID_KEY = "traceId";
    private static final String SPAN_ID_KEY = "spanId";
    private static final ThreadLocal<TraceContext> CONTEXT = new ThreadLocal<>();

    private TraceContextHolder() {
    }

    public static void start(String traceId) {
        start(traceId, null, true, 1D);
    }

    public static void start(String traceId, String initialParentSpanId) {
        start(traceId, initialParentSpanId, true, 1D);
    }

    public static void start(String traceId, String initialParentSpanId, boolean sampled) {
        start(traceId, initialParentSpanId, sampled, 1D);
    }

    public static void start(
            String traceId,
            String initialParentSpanId,
            boolean sampled,
            double successSampleWeight) {
        clear();
        TraceContext context = new TraceContext(
                traceId, initialParentSpanId, sampled, successSampleWeight
        );
        CONTEXT.set(context);
        MDC.put(TRACE_ID_KEY, traceId);
        updateSpanMdc(context.currentSpanId());
    }

    public static boolean isActive() {
        return CONTEXT.get() != null;
    }

    public static String traceId() {
        TraceContext context = CONTEXT.get();
        return context == null ? null : context.traceId();
    }

    static String currentSpanId() {
        TraceContext context = CONTEXT.get();
        return context == null ? null : context.currentSpanId();
    }

    static void pushSpan(String spanId) {
        TraceContext context = CONTEXT.get();
        if (context == null) {
            return;
        }
        context.pushSpan(spanId);
        updateSpanMdc(spanId);
    }

    static void popSpan(String spanId) {
        TraceContext context = CONTEXT.get();
        if (context == null) {
            return;
        }
        context.popSpan(spanId);
        updateSpanMdc(context.currentSpanId());
    }

    static void addEvent(TraceEvent event) {
        TraceContext context = CONTEXT.get();
        if (context != null) {
            context.addEvent(event);
        }
    }

    static boolean isTraceComplete() {
        TraceContext context = CONTEXT.get();
        return context != null && context.isComplete();
    }

    static List<TraceEvent> drainEventsForWrite() {
        TraceContext context = CONTEXT.get();
        return context == null ? List.of() : context.drainEventsForWrite();
    }

    public static void markFailure(Throwable throwable) {
        TraceContext context = CONTEXT.get();
        if (context != null && throwable != null) {
            context.markFailure(throwable);
        }
    }

    public static Throwable currentFailure() {
        TraceContext context = CONTEXT.get();
        return context == null ? null : context.failure();
    }

    public static void clear() {
        CONTEXT.remove();
        MDC.remove(TRACE_ID_KEY);
        MDC.remove(SPAN_ID_KEY);
    }

    private static void updateSpanMdc(String spanId) {
        if (spanId == null || spanId.isBlank()) {
            MDC.remove(SPAN_ID_KEY);
        } else {
            MDC.put(SPAN_ID_KEY, spanId);
        }
    }
}
