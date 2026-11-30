package com.spy.server.observability.instrumentation;

import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSpan;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Intercepts({
        @Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class}),
        @Signature(type = Executor.class, method = "query", args = {
                MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class
        }),
        @Signature(type = Executor.class, method = "query", args = {
                MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class,
                org.apache.ibatis.cache.CacheKey.class, org.apache.ibatis.mapping.BoundSql.class
        })
})
public class TraceMybatisInterceptor implements Interceptor {

    private static final String MAPPER_PREFIX = "com.spy.server.mapper.";

    private final TraceRecorder traceRecorder;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        if (!TraceContextHolder.isActive()) {
            return invocation.proceed();
        }

        MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
        String operation = mappedStatement.getId();
        if (operation.startsWith(MAPPER_PREFIX)) {
            operation = operation.substring(MAPPER_PREFIX.length());
        }

        try (TraceSpan span = traceRecorder.startSpan("COMPONENT_CALL", "MYSQL", operation)) {
            try {
                Object result = invocation.proceed();
                span.success();
                return result;
            } catch (Throwable throwable) {
                span.failure(throwable);
                throw throwable;
            }
        }
    }
}
