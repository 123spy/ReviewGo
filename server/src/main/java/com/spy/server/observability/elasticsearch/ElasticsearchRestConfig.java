package com.spy.server.observability.elasticsearch;

import com.spy.server.observability.config.ObservabilityProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.http.HttpClient;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;

@Configuration
public class ElasticsearchRestConfig {

    @Bean
    @Qualifier("observabilityElasticsearchClient")
    public RestClient observabilityElasticsearchClient(
            RestClient.Builder builder,
            ObservabilityProperties properties) throws GeneralSecurityException {
        ObservabilityProperties.Elasticsearch elasticsearch = properties.getElasticsearch();
        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3));

        if (elasticsearch.isTrustAllCertificates()) {
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{new TrustAllManager()}, new SecureRandom());
            SSLParameters sslParameters = new SSLParameters();
            sslParameters.setEndpointIdentificationAlgorithm("");
            httpClientBuilder.sslContext(sslContext).sslParameters(sslParameters);
        }

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClientBuilder.build());
        requestFactory.setReadTimeout(Duration.ofSeconds(8));

        RestClient.Builder configured = builder
                .baseUrl(elasticsearch.getBaseUrl())
                .requestFactory(requestFactory);
        if (elasticsearch.getUsername() != null && !elasticsearch.getUsername().isBlank()) {
            configured.defaultHeaders(headers -> headers.setBasicAuth(
                    elasticsearch.getUsername(),
                    elasticsearch.getPassword() == null ? "" : elasticsearch.getPassword()
            ));
        }
        return configured.build();
    }

    private static final class TrustAllManager implements X509TrustManager {
        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }
}
