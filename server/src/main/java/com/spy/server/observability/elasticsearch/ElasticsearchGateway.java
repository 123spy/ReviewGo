package com.spy.server.observability.elasticsearch;

import com.fasterxml.jackson.databind.JsonNode;
import com.spy.server.observability.config.ObservabilityProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ElasticsearchGateway {

    private final RestClient restClient;

    private final ObservabilityProperties properties;

    public ElasticsearchGateway(
            @Qualifier("observabilityElasticsearchClient") RestClient restClient,
            ObservabilityProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public JsonNode search(JsonNode request) {
        ensureEnabled();
        return restClient.post()
                .uri("/" + properties.getElasticsearch().getIndexPattern() + "/_search")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode clusterHealth() {
        ensureEnabled();
        return restClient.get()
                .uri("/_cluster/health")
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode put(String path, JsonNode request) {
        ensureEnabled();
        return restClient.put()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(JsonNode.class);
    }

    private void ensureEnabled() {
        if (!properties.getElasticsearch().isEnabled()) {
            throw new IllegalStateException("Elasticsearch observability is disabled");
        }
    }
}
