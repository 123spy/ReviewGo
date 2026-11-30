package com.spy.server.observability.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonitorOverviewVO {

    private boolean available;
    private String message;
    private String clusterStatus;
    private Integer windowMinutes;
    private String generatedAt;
    private HttpSummary http;

    @Builder.Default
    private List<ComponentHealth> components = new ArrayList<>();

    @Builder.Default
    private List<TrendPoint> trend = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HttpSummary {
        private long requests;
        private long failures;
        private double failureRate;
        private double averageDurationMs;
        private double p95DurationMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComponentHealth {
        private String component;
        private String state;
        private long calls;
        private long failures;
        private double failureRate;
        private double averageDurationMs;
        private double p95DurationMs;
        private String lastSeenAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrendPoint {
        private String time;
        private long requests;
        private long failures;
        private double averageDurationMs;
    }
}
