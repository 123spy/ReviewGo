package com.spy.server.observability.trace;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spy.server.observability.model.TraceEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TraceEventWriter {

    public static final String TRACE_LOGGER_NAME = "TRACE_EVENT";

    private static final Logger TRACE_LOGGER = LoggerFactory.getLogger(TRACE_LOGGER_NAME);

    private final ObjectMapper objectMapper;

    public void write(TraceEvent event) {
        try {
            TRACE_LOGGER.info(objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException exception) {
            log.warn("链路事件序列化失败：traceId={}，operation={}", event.getTraceId(), event.getOperation(), exception);
        }
    }
}
