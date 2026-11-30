package com.spy.server.observability.trace;

import java.util.UUID;

public final class TraceIds {

    private TraceIds() {
    }

    public static String nextTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static String nextSpanId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    public static String normalizeIncomingTraceId(String value) {
        if (value == null) {
            return nextTraceId();
        }
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 64 || !normalized.matches("[A-Za-z0-9_-]+")) {
            return nextTraceId();
        }
        return normalized;
    }
}
