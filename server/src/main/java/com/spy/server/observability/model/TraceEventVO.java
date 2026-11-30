package com.spy.server.observability.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class TraceEventVO {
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
