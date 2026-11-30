package com.spy.server.observability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spy.server.observability.elasticsearch.ElasticsearchGateway;
import com.spy.server.observability.model.MonitorOverviewVO;
import com.spy.server.observability.model.TraceEventVO;
import com.spy.server.observability.model.TracePageVO;
import com.spy.server.observability.service.MonitorQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MonitorQueryServiceTest {

    private ElasticsearchGateway gateway;
    private ObjectMapper objectMapper;
    private MonitorQueryService service;

    @BeforeEach
    void setUp() {
        gateway = mock(ElasticsearchGateway.class);
        objectMapper = new ObjectMapper().findAndRegisterModules();
        service = new MonitorQueryService(gateway, objectMapper);
    }

    @Test
    void shouldParseOverviewAndResolveComponentHealth() throws Exception {
        when(gateway.clusterHealth()).thenReturn(json("{\"status\":\"green\"}"));
        when(gateway.search(any())).thenReturn(json("""
                {
                  "aggregations": {
                    "http": {
                      "doc_count": 10,
                      "estimated_calls": {"value": 91.0},
                      "failures": {"doc_count": 1},
                      "average_duration": {"value": 42.5},
                      "p95_duration": {"values": {"95.0": 88.0}}
                    },
                    "components": {
                      "buckets": [
                        {
                          "key": "REDIS",
                          "doc_count": 20,
                          "estimated_calls": {"value": 200.0},
                          "failures": {"doc_count": 0},
                          "average_duration": {"value": 5.1},
                          "p95_duration": {"values": {"95.0": 12.0}},
                          "last_seen": {"value_as_string": "2026-08-29T10:00:00Z"}
                        },
                        {
                          "key": "MYSQL",
                          "doc_count": 5,
                          "failures": {"doc_count": 1},
                          "average_duration": {"value": 120.0},
                          "p95_duration": {"values": {"95.0": 260.0}},
                          "last_seen": {"value_as_string": "2026-08-29T10:00:01Z"}
                        }
                      ]
                    },
                    "trend": {
                      "over_time": {
                        "buckets": [
                          {
                            "key_as_string": "2026-08-29T10:00:00Z",
                            "doc_count": 4,
                            "failures": {"doc_count": 1},
                            "average_duration": {"value": 50.0}
                          }
                        ]
                      }
                    }
                  }
                }
                """));

        MonitorOverviewVO overview = service.overview(12);

        assertThat(overview.isAvailable()).isTrue();
        assertThat(overview.getWindowMinutes()).isEqualTo(15);
        assertThat(overview.getClusterStatus()).isEqualTo("green");
        assertThat(overview.getHttp().getRequests()).isEqualTo(91);
        assertThat(overview.getHttp().getFailures()).isEqualTo(1);
        assertThat(overview.getHttp().getFailureRate()).isEqualTo(1.1);
        assertThat(component(overview, "REDIS").getCalls()).isEqualTo(200);
        assertThat(overview.getHttp().getP95DurationMs()).isEqualTo(88.0);
        assertThat(component(overview, "REDIS").getState()).isEqualTo("HEALTHY");
        assertThat(component(overview, "MYSQL").getState()).isEqualTo("UNHEALTHY");
        assertThat(component(overview, "RABBITMQ").getState()).isEqualTo("UNKNOWN");
        assertThat(overview.getTrend()).hasSize(1);

        ArgumentCaptor<JsonNode> requestCaptor = ArgumentCaptor.forClass(JsonNode.class);
        verify(gateway).search(requestCaptor.capture());
        JsonNode request = requestCaptor.getValue();
        assertThat(request.path("query").path("range").path("@timestamp").path("gte").asText())
                .isEqualTo("now-15m");
        assertThat(request.path("aggs").path("trend").path("aggs").path("over_time")
                .path("date_histogram").path("fixed_interval").asText()).isEqualTo("30s");
        assertThat(request.toString()).contains("sampleWeight", "estimated_calls");
    }

    @Test
    void shouldTreatMissingIndexAsConnectedButWaitingForData() {
        when(gateway.clusterHealth()).thenReturn(json("{\"status\":\"green\"}"));
        when(gateway.search(any())).thenThrow(new RuntimeException("index_not_found_exception"));

        MonitorOverviewVO overview = service.overview(5);

        assertThat(overview.isAvailable()).isTrue();
        assertThat(overview.getMessage()).contains("等待第一批链路日志");
        assertThat(overview.getComponents()).allMatch(component -> "UNKNOWN".equals(component.getState()));
    }

    @Test
    void shouldBuildFilteredTraceQueryAndParseHits() throws Exception {
        when(gateway.search(any())).thenReturn(json("""
                {
                  "hits": {
                    "total": {"value": 1},
                    "hits": [
                      {
                        "_source": {
                          "@timestamp": "2026-08-29T10:01:00Z",
                          "traceId": "trace-1",
                          "eventType": "HTTP",
                          "route": "/shop/{id}",
                          "httpMethod": "GET",
                          "httpStatus": 200,
                          "status": "SUCCESS",
                          "durationMs": 36
                        }
                      }
                    ]
                  }
                }
                """));

        TracePageVO page = service.listTraces(60, 500, "success", "SHOP", 20L);

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords()).singleElement().satisfies(trace -> {
            assertThat(trace.getTraceId()).isEqualTo("trace-1");
            assertThat(trace.getRoute()).isEqualTo("/shop/{id}");
            assertThat(trace.getDurationMs()).isEqualTo(36L);
        });

        ArgumentCaptor<JsonNode> requestCaptor = ArgumentCaptor.forClass(JsonNode.class);
        verify(gateway).search(requestCaptor.capture());
        JsonNode request = requestCaptor.getValue();
        assertThat(request.path("size").asInt()).isEqualTo(100);
        assertThat(request.path("query").path("bool").path("filter").toString())
                .contains("SUCCESS", "*shop*", "durationMs");
    }

    @Test
    void shouldSortTraceDetailChronologically() throws Exception {
        when(gateway.search(any())).thenReturn(json("""
                {
                  "hits": {
                    "hits": [
                      {"_source": {"@timestamp": "2026-08-29T10:00:02Z", "traceId": "trace-1", "spanId": "child"}},
                      {"_source": {"@timestamp": "2026-08-29T10:00:01Z", "traceId": "trace-1", "spanId": "root"}}
                    ]
                  }
                }
                """));

        List<TraceEventVO> events = service.traceDetail("trace-1");

        assertThat(events).extracting(TraceEventVO::getSpanId).containsExactly("root", "child");
    }

    private MonitorOverviewVO.ComponentHealth component(MonitorOverviewVO overview, String name) {
        return overview.getComponents().stream()
                .filter(component -> name.equals(component.getComponent()))
                .findFirst()
                .orElseThrow();
    }

    private JsonNode json(String value) {
        try {
            return objectMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalArgumentException(exception);
        }
    }
}
