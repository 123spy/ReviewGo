package com.spy.server.observability.elasticsearch;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.spy.server.observability.config.ObservabilityProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class TraceIndexInitializer implements ApplicationRunner {

    private final ElasticsearchGateway gateway;

    private final ObservabilityProperties properties;

    private final ObjectMapper objectMapper;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.getElasticsearch().isEnabled()) {
            return;
        }
        try {
            gateway.put(
                    "/_index_template/" + properties.getElasticsearch().getTemplateName(),
                    createTemplate()
            );
            log.info("链路日志索引模板初始化完成：模板={}，索引模式={}",
                    properties.getElasticsearch().getTemplateName(),
                    properties.getElasticsearch().getIndexPattern());
        } catch (Exception exception) {
            log.warn("链路日志索引模板暂未初始化，请检查 Elasticsearch 地址和凭据：{}", exception.getMessage());
        }
    }

    private ObjectNode createTemplate() {
        ObjectNode root = objectMapper.createObjectNode();
        root.putArray("index_patterns").add(properties.getElasticsearch().getIndexPattern());
        root.put("priority", 200);

        ObjectNode template = root.putObject("template");
        ObjectNode settings = template.putObject("settings");
        settings.put("number_of_shards", 1);
        settings.put("number_of_replicas", 0);
        settings.put("refresh_interval", "2s");

        ObjectNode mappings = template.putObject("mappings");
        mappings.put("dynamic", false);
        ObjectNode fields = mappings.putObject("properties");
        field(fields, "@timestamp", "date");
        field(fields, "serviceName", "keyword");
        field(fields, "environment", "keyword");
        field(fields, "eventType", "keyword");
        field(fields, "traceId", "keyword");
        field(fields, "spanId", "keyword");
        field(fields, "parentSpanId", "keyword");
        field(fields, "component", "keyword");
        field(fields, "operation", "keyword");
        field(fields, "status", "keyword");
        field(fields, "durationMs", "long");
        field(fields, "sampleWeight", "double");
        field(fields, "httpMethod", "keyword");
        field(fields, "route", "keyword");
        field(fields, "httpStatus", "integer");
        field(fields, "messageId", "keyword");
        field(fields, "destination", "keyword");
        field(fields, "queueWaitMs", "long");
        field(fields, "errorType", "keyword");
        field(fields, "errorMessage", "text");
        return root;
    }

    private void field(ObjectNode fields, String name, String type) {
        fields.putObject(name).put("type", type);
    }
}
