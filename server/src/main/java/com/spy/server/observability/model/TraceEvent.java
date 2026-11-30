package com.spy.server.observability.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TraceEvent {

    @JsonProperty("@timestamp")
    private String timestamp;

    private String serviceName;

    private String environment;

    private String eventType;

    private String traceId;

    private String spanId;

    private String parentSpanId;

    private String component;

    private String operation;

    private String status;

    private Long durationMs;

    /**
     * 聚合权重：10% 成功采样时为 10，异常全量事件为 1。
     */
    private Double sampleWeight;

    private String httpMethod;

    private String route;

    private Integer httpStatus;

    private String messageId;

    private String destination;

    private Long queueWaitMs;

    private String errorType;

    private String errorMessage;
}
