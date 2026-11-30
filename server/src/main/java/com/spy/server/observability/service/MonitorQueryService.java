package com.spy.server.observability.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.spy.server.observability.elasticsearch.ElasticsearchGateway;
import com.spy.server.observability.model.MonitorOverviewVO;
import com.spy.server.observability.model.TraceEventVO;
import com.spy.server.observability.model.TracePageVO;
import com.spy.server.observability.model.TraceSummaryVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MonitorQueryService {

    private static final List<String> OBSERVED_COMPONENTS = List.of("REDIS", "MYSQL", "RABBITMQ");

    private static final Map<String, Double> P95_DEGRADED_THRESHOLDS = Map.of(
            "REDIS", 50D,
            "MYSQL", 300D,
            "RABBITMQ", 100D
    );

    private final ElasticsearchGateway gateway;

    private final ObjectMapper objectMapper;

    public MonitorOverviewVO overview(int requestedWindowMinutes) {
        int windowMinutes = normalizeWindow(requestedWindowMinutes);
        try {
            JsonNode clusterHealth = gateway.clusterHealth();
            JsonNode response = gateway.search(buildOverviewRequest(windowMinutes));
            return parseOverview(response, clusterHealth.path("status").asText("unknown"), windowMinutes);
        } catch (Exception exception) {
            if (isIndexMissing(exception)) {
                return emptyOverview(true, "Elasticsearch 已连接，正在等待第一批链路日志", "green", windowMinutes);
            }
            return emptyOverview(false, friendlyConnectionMessage(exception), "unavailable", windowMinutes);
        }
    }

    public TracePageVO listTraces(
            int requestedWindowMinutes,
            int requestedSize,
            String status,
            String route,
            Long minDurationMs) {
        int windowMinutes = normalizeWindow(requestedWindowMinutes);
        int size = Math.max(1, Math.min(requestedSize, 100));
        try {
            JsonNode response = gateway.search(buildTraceListRequest(
                    windowMinutes, size, status, route, minDurationMs
            ));
            List<TraceSummaryVO> records = new ArrayList<>();
            for (JsonNode hit : response.path("hits").path("hits")) {
                TraceEventVO event = objectMapper.treeToValue(hit.path("_source"), TraceEventVO.class);
                records.add(TraceSummaryVO.builder()
                        .timestamp(event.getTimestamp())
                        .traceId(event.getTraceId())
                        .route(event.getRoute())
                        .httpMethod(event.getHttpMethod())
                        .httpStatus(event.getHttpStatus())
                        .status(event.getStatus())
                        .durationMs(event.getDurationMs())
                        .build());
            }
            return TracePageVO.builder()
                    .total(response.path("hits").path("total").path("value").asLong(records.size()))
                    .records(records)
                    .build();
        } catch (Exception exception) {
            if (isIndexMissing(exception)) {
                return TracePageVO.builder().total(0).build();
            }
            throw new IllegalStateException(friendlyConnectionMessage(exception), exception);
        }
    }

    public List<TraceEventVO> traceDetail(String traceId) {
        if (StringUtils.isBlank(traceId) || traceId.length() > 64) {
            return List.of();
        }
        try {
            ObjectNode request = objectMapper.createObjectNode();
            request.put("size", 500);
            request.set("query", termQuery("traceId", traceId));
            request.putArray("sort").addObject().putObject("@timestamp").put("order", "asc");

            JsonNode response = gateway.search(request);
            List<TraceEventVO> events = new ArrayList<>();
            for (JsonNode hit : response.path("hits").path("hits")) {
                events.add(objectMapper.treeToValue(hit.path("_source"), TraceEventVO.class));
            }
            events.sort(Comparator.comparing(TraceEventVO::getTimestamp, Comparator.nullsLast(String::compareTo)));
            return events;
        } catch (Exception exception) {
            if (isIndexMissing(exception)) {
                return List.of();
            }
            throw new IllegalStateException(friendlyConnectionMessage(exception), exception);
        }
    }

    private ObjectNode buildOverviewRequest(int windowMinutes) {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("size", 0);
        request.set("query", rangeFromNow(windowMinutes));

        ObjectNode aggregations = request.putObject("aggs");
        ObjectNode http = aggregations.putObject("http");
        http.set("filter", termQuery("eventType", "HTTP"));
        addDurationAggregations(http.putObject("aggs"));

        ObjectNode components = aggregations.putObject("components");
        components.putObject("terms").put("field", "component").put("size", 10);
        addDurationAggregations(components.putObject("aggs"));

        ObjectNode trend = aggregations.putObject("trend");
        trend.set("filter", termQuery("eventType", "HTTP"));
        ObjectNode trendAggs = trend.putObject("aggs");
        ObjectNode overTime = trendAggs.putObject("over_time");
        overTime.putObject("date_histogram")
                .put("field", "@timestamp")
                .put("fixed_interval", trendInterval(windowMinutes))
                .put("min_doc_count", 0);
        ObjectNode bucketAggs = overTime.putObject("aggs");
        addEstimatedCallsAggregation(bucketAggs);
        bucketAggs.putObject("failures").set("filter", termQuery("status", "FAILED"));
        bucketAggs.putObject("average_duration").putObject("avg").put("field", "durationMs");
        return request;
    }

    private void addDurationAggregations(ObjectNode aggregations) {
        addEstimatedCallsAggregation(aggregations);
        aggregations.putObject("failures").set("filter", termQuery("status", "FAILED"));
        aggregations.putObject("average_duration").putObject("avg").put("field", "durationMs");
        aggregations.putObject("p95_duration")
                .putObject("percentiles")
                .put("field", "durationMs")
                .putArray("percents").add(95);
        aggregations.putObject("last_seen").putObject("max").put("field", "@timestamp");
    }

    private void addEstimatedCallsAggregation(ObjectNode aggregations) {
        aggregations.putObject("estimated_calls")
                .putObject("sum")
                .put("field", "sampleWeight")
                .put("missing", 1);
    }

    private ObjectNode buildTraceListRequest(
            int windowMinutes,
            int size,
            String status,
            String route,
            Long minDurationMs) {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("size", size);
        request.put("track_total_hits", true);

        ArrayNode filters = request.putObject("query").putObject("bool").putArray("filter");
        filters.add(rangeFromNow(windowMinutes));
        filters.add(termQuery("eventType", "HTTP"));
        if (StringUtils.isNotBlank(status)) {
            filters.add(termQuery("status", status.toUpperCase(Locale.ROOT)));
        }
        if (StringUtils.isNotBlank(route)) {
            ObjectNode wildcard = objectMapper.createObjectNode();
            wildcard.putObject("wildcard").putObject("route")
                    .put("value", "*" + route.trim().toLowerCase(Locale.ROOT) + "*")
                    .put("case_insensitive", true);
            filters.add(wildcard);
        }
        if (minDurationMs != null && minDurationMs > 0) {
            ObjectNode durationRange = objectMapper.createObjectNode();
            durationRange.putObject("range").putObject("durationMs").put("gte", minDurationMs);
            filters.add(durationRange);
        }

        request.putArray("sort").addObject().putObject("@timestamp").put("order", "desc");
        return request;
    }

    private MonitorOverviewVO parseOverview(JsonNode response, String clusterStatus, int windowMinutes) {
        JsonNode aggregations = response.path("aggregations");
        JsonNode http = aggregations.path("http");
        long requestCount = estimatedCalls(http);
        long requestFailures = http.path("failures").path("doc_count").asLong();

        Map<String, MonitorOverviewVO.ComponentHealth> healthByComponent = new HashMap<>();
        for (JsonNode bucket : aggregations.path("components").path("buckets")) {
            String component = bucket.path("key").asText();
            if (!OBSERVED_COMPONENTS.contains(component)) {
                continue;
            }
            long calls = estimatedCalls(bucket);
            long failures = bucket.path("failures").path("doc_count").asLong();
            double p95 = percentile(bucket.path("p95_duration"));
            healthByComponent.put(component, MonitorOverviewVO.ComponentHealth.builder()
                    .component(component)
                    .state(resolveState(component, calls, failures, p95))
                    .calls(calls)
                    .failures(failures)
                    .failureRate(rate(failures, calls))
                    .averageDurationMs(round(bucket.path("average_duration").path("value").asDouble(0)))
                    .p95DurationMs(round(p95))
                    .lastSeenAt(bucket.path("last_seen").path("value_as_string").asText(null))
                    .build());
        }

        List<MonitorOverviewVO.ComponentHealth> components = OBSERVED_COMPONENTS.stream()
                .map(component -> healthByComponent.getOrDefault(component,
                        MonitorOverviewVO.ComponentHealth.builder()
                                .component(component)
                                .state("UNKNOWN")
                                .calls(0)
                                .failures(0)
                                .failureRate(0)
                                .averageDurationMs(0)
                                .p95DurationMs(0)
                                .build()))
                .toList();

        List<MonitorOverviewVO.TrendPoint> trend = new ArrayList<>();
        for (JsonNode bucket : aggregations.path("trend").path("over_time").path("buckets")) {
            trend.add(MonitorOverviewVO.TrendPoint.builder()
                    .time(bucket.path("key_as_string").asText())
                    .requests(estimatedCalls(bucket))
                    .failures(bucket.path("failures").path("doc_count").asLong())
                    .averageDurationMs(round(bucket.path("average_duration").path("value").asDouble(0)))
                    .build());
        }

        return MonitorOverviewVO.builder()
                .available(true)
                .message(requestCount == 0 ? "Elasticsearch 已连接，当前时间窗口暂无 HTTP 链路" : "链路数据读取正常")
                .clusterStatus(clusterStatus)
                .windowMinutes(windowMinutes)
                .generatedAt(OffsetDateTime.now().toString())
                .http(MonitorOverviewVO.HttpSummary.builder()
                        .requests(requestCount)
                        .failures(requestFailures)
                        .failureRate(rate(requestFailures, requestCount))
                        .averageDurationMs(round(http.path("average_duration").path("value").asDouble(0)))
                        .p95DurationMs(round(percentile(http.path("p95_duration"))))
                        .build())
                .components(components)
                .trend(trend)
                .build();
    }

    private MonitorOverviewVO emptyOverview(boolean available, String message, String clusterStatus, int windowMinutes) {
        List<MonitorOverviewVO.ComponentHealth> components = OBSERVED_COMPONENTS.stream()
                .map(component -> MonitorOverviewVO.ComponentHealth.builder()
                        .component(component)
                        .state("UNKNOWN")
                        .calls(0)
                        .failures(0)
                        .failureRate(0)
                        .averageDurationMs(0)
                        .p95DurationMs(0)
                        .build())
                .toList();
        return MonitorOverviewVO.builder()
                .available(available)
                .message(message)
                .clusterStatus(clusterStatus)
                .windowMinutes(windowMinutes)
                .generatedAt(OffsetDateTime.now().toString())
                .http(MonitorOverviewVO.HttpSummary.builder().build())
                .components(components)
                .build();
    }

    private ObjectNode termQuery(String field, String value) {
        ObjectNode query = objectMapper.createObjectNode();
        query.putObject("term").put(field, value);
        return query;
    }

    private ObjectNode rangeFromNow(int windowMinutes) {
        ObjectNode query = objectMapper.createObjectNode();
        query.putObject("range").putObject("@timestamp").put("gte", "now-" + windowMinutes + "m");
        return query;
    }

    private String resolveState(String component, long calls, long failures, double p95) {
        if (calls == 0) {
            return "UNKNOWN";
        }
        double failureRate = rate(failures, calls);
        if (failureRate >= 20D) {
            return "UNHEALTHY";
        }
        if (failureRate >= 5D || p95 > P95_DEGRADED_THRESHOLDS.getOrDefault(component, 200D)) {
            return "DEGRADED";
        }
        return "HEALTHY";
    }

    private int normalizeWindow(int windowMinutes) {
        if (windowMinutes <= 5) {
            return 5;
        }
        if (windowMinutes <= 15) {
            return 15;
        }
        return 60;
    }

    private String trendInterval(int windowMinutes) {
        return switch (windowMinutes) {
            case 5 -> "15s";
            case 15 -> "30s";
            default -> "2m";
        };
    }

    private double percentile(JsonNode percentileAggregation) {
        JsonNode value = percentileAggregation.path("values").path("95.0");
        return value.isNumber() ? value.asDouble() : 0D;
    }

    private long estimatedCalls(JsonNode aggregation) {
        JsonNode value = aggregation.path("estimated_calls").path("value");
        return value.isNumber() ? Math.round(value.asDouble()) : aggregation.path("doc_count").asLong();
    }

    private double rate(long failures, long total) {
        return total == 0 ? 0D : round(failures * 100D / total);
    }

    private double round(double value) {
        if (!Double.isFinite(value)) {
            return 0D;
        }
        return Math.round(value * 100D) / 100D;
    }

    private boolean isIndexMissing(Exception exception) {
        String message = exception.getMessage();
        return message != null && (message.contains("index_not_found_exception") || message.contains("404 Not Found"));
    }

    private String friendlyConnectionMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return "无法连接 Elasticsearch，请检查服务状态和连接配置";
        }
        if (message.contains("401") || message.contains("Unauthorized")) {
            return "Elasticsearch 认证失败，请配置 ELASTICSEARCH_PASSWORD";
        }
        if (message.contains("Connection refused") || message.contains("connect timed out")) {
            return "Elasticsearch 未启动或无法访问";
        }
        return "Elasticsearch 暂不可用：" + message;
    }
}
