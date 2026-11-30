package com.spy.server.observability.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "observability")
public class ObservabilityProperties {

    private boolean enabled = true;

    private String serviceName = "dianping-server";

    private String environment = "dev";

    private List<String> excludedPaths = new ArrayList<>(List.of(
            "/monitor",
            "/v3/api-docs",
            "/swagger-ui",
            "/doc.html",
            "/favicon.ico"
    ));

    private Sampling sampling = new Sampling();

    private Elasticsearch elasticsearch = new Elasticsearch();

    @Data
    public static class Sampling {

        /**
         * 成功链路采样百分比，取值范围 0-100；异常链路不受该值影响。
         */
        private int successPercentage = 10;
    }

    @Data
    public static class Elasticsearch {

        private boolean enabled = true;

        private String baseUrl = "https://localhost:9200";

        private String username = "elastic";

        private String password = "";

        private boolean trustAllCertificates = true;

        private String indexPattern = "dianping-trace-*";

        private String templateName = "dianping-trace-template";
    }
}
