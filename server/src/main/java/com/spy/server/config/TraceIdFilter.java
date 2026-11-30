package com.spy.server.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.spy.server.observability.config.ObservabilityProperties;
import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.observability.trace.TraceIds;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSampler;
import com.spy.server.observability.trace.TraceSpan;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class TraceIdFilter extends OncePerRequestFilter {

    private static final String TRACE_ID_HEADER = "X-Trace-Id";

    private final TraceRecorder traceRecorder;

    private final ObservabilityProperties properties;

    private final TraceSampler traceSampler;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return true;
        }
        String path = request.getServletPath();
        return properties.getExcludedPaths().stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = TraceIds.normalizeIncomingTraceId(request.getHeader(TRACE_ID_HEADER));
        TraceContextHolder.start(
                traceId,
                null,
                traceSampler.shouldSample(traceId),
                traceSampler.successSampleWeight()
        );
        response.setHeader(TRACE_ID_HEADER, traceId);

        TraceSpan span = traceRecorder.startSpan("HTTP", "HTTP", request.getMethod() + " " + request.getServletPath());
        try (span) {
            try {
                filterChain.doFilter(request, response);
            } catch (ServletException | IOException | RuntimeException exception) {
                TraceContextHolder.markFailure(exception);
                throw exception;
            } finally {
                String route = resolveRoute(request);
                span.http(request.getMethod(), route, response.getStatus());
                Throwable failure = TraceContextHolder.currentFailure();
                if (failure != null) {
                    span.failure(failure);
                } else if (response.getStatus() >= 500) {
                    span.failure("HttpServerError", "HTTP status " + response.getStatus());
                } else {
                    span.success();
                }
            }
        } finally {
            TraceContextHolder.clear();
        }
    }

    private String resolveRoute(HttpServletRequest request) {
        Object routePattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return routePattern == null ? request.getServletPath() : routePattern.toString();
    }
}
