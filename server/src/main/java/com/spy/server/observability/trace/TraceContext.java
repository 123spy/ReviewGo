package com.spy.server.observability.trace;

import com.spy.server.observability.model.TraceEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

final class TraceContext {

    private final String traceId;

    private final boolean sampled;

    private final double successSampleWeight;

    private final Deque<String> spanStack = new ArrayDeque<>();

    private final List<TraceEvent> events = new ArrayList<>();

    private int localSpanDepth;

    private boolean failed;

    private Throwable failure;

    TraceContext(String traceId, String initialParentSpanId, boolean sampled, double successSampleWeight) {
        this.traceId = traceId;
        this.sampled = sampled;
        this.successSampleWeight = successSampleWeight;
        if (initialParentSpanId != null && !initialParentSpanId.isBlank()) {
            spanStack.push(initialParentSpanId);
        }
    }

    String traceId() {
        return traceId;
    }

    String currentSpanId() {
        return spanStack.peek();
    }

    void pushSpan(String spanId) {
        spanStack.push(spanId);
        localSpanDepth++;
    }

    void popSpan(String spanId) {
        if (spanId != null && spanId.equals(spanStack.peek())) {
            spanStack.pop();
            localSpanDepth = Math.max(0, localSpanDepth - 1);
            return;
        }
        if (spanStack.remove(spanId)) {
            localSpanDepth = Math.max(0, localSpanDepth - 1);
        }
    }

    boolean isComplete() {
        return localSpanDepth == 0;
    }

    void addEvent(TraceEvent event) {
        events.add(event);
        if ("FAILED".equals(event.getStatus())) {
            failed = true;
        }
    }

    List<TraceEvent> drainEventsForWrite() {
        if (!sampled && !failed) {
            events.clear();
            return List.of();
        }
        double sampleWeight = failed ? 1D : successSampleWeight;
        events.forEach(event -> event.setSampleWeight(sampleWeight));
        List<TraceEvent> result = List.copyOf(events);
        events.clear();
        return result;
    }

    Throwable failure() {
        return failure;
    }

    void markFailure(Throwable throwable) {
        if (failure == null) {
            failure = throwable;
        }
    }
}
