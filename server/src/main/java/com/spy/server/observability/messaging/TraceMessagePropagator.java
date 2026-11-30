package com.spy.server.observability.messaging;

import com.spy.server.observability.trace.TraceSpan;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Component;

@Component
public class TraceMessagePropagator {

    public static final String TRACE_ID_HEADER = "x-trace-id";
    public static final String PARENT_SPAN_ID_HEADER = "x-parent-span-id";
    public static final String PUBLISHED_AT_HEADER = "x-published-at";

    public void inject(MessageProperties properties, TraceSpan producerSpan) {
        if (producerSpan == null || producerSpan.isNoop()) {
            return;
        }
        properties.setHeader(TRACE_ID_HEADER, producerSpan.getTraceId());
        properties.setHeader(PARENT_SPAN_ID_HEADER, producerSpan.getSpanId());
        properties.setHeader(PUBLISHED_AT_HEADER, System.currentTimeMillis());
    }

    public String traceId(MessageProperties properties) {
        return readString(properties, TRACE_ID_HEADER);
    }

    public String parentSpanId(MessageProperties properties) {
        return readString(properties, PARENT_SPAN_ID_HEADER);
    }

    public Long publishedAt(MessageProperties properties) {
        Object value = properties.getHeaders().get(PUBLISHED_AT_HEADER);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String readString(MessageProperties properties, String key) {
        Object value = properties.getHeaders().get(key);
        return value == null ? null : value.toString();
    }
}
