package com.spy.server.observability.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceSummaryVO {
    private String timestamp;
    private String traceId;
    private String route;
    private String httpMethod;
    private Integer httpStatus;
    private String status;
    private Long durationMs;
}
