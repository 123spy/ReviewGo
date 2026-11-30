package com.spy.server.observability;

import com.spy.server.observability.config.ObservabilityProperties;
import com.spy.server.observability.model.TraceEvent;
import com.spy.server.observability.trace.TraceContextHolder;
import com.spy.server.observability.trace.TraceEventWriter;
import com.spy.server.observability.trace.TraceRecorder;
import com.spy.server.observability.trace.TraceSampler;
import com.spy.server.observability.trace.TraceSpan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class TraceSamplingTest {

    private static final int REQUEST_COUNT = 10_000;
    private static final int EVENTS_PER_TRACE = 4;

    private final TraceEventWriter writer = mock(TraceEventWriter.class);
    private final ObservabilityProperties properties = new ObservabilityProperties();
    private final TraceRecorder recorder = new TraceRecorder(writer, properties);
    private final TraceSampler sampler = new TraceSampler(properties);

    @AfterEach
    void tearDown() {
        TraceContextHolder.clear();
    }

    @ParameterizedTest(name = "成功链路采样比例 {0}%")
    @ValueSource(ints = {10, 50, 100})
    void shouldProduceExpectedNumberOfSuccessfulTraceEvents(int percentage) {
        properties.getSampling().setSuccessPercentage(percentage);

        for (int i = 0; i < REQUEST_COUNT; i++) {
            String traceId = "sampling-trace-" + i;
            TraceContextHolder.start(
                    traceId, null, sampler.shouldSample(traceId), sampler.successSampleWeight()
            );
            try (TraceSpan http = recorder.startSpan("HTTP", "HTTP", "GET /sampling-test")) {
                recorder.record("REDIS", "GET sampling cache", () -> "value");
                recorder.record("MYSQL", "SamplingMapper.select", () -> 1);
                recorder.record("RABBITMQ", "publish sampling.queue", () -> true);
                http.success();
            } finally {
                TraceContextHolder.clear();
            }
        }

        int writtenEvents = mockingDetails(writer).getInvocations().size();
        int retainedTraces = writtenEvents / EVENTS_PER_TRACE;
        double actualPercentage = retainedTraces * 100D / REQUEST_COUNT;
        System.out.printf(
                "SAMPLING_RESULT configured=%d%% requests=%d retainedTraces=%d events=%d actual=%.2f%%%n",
                percentage, REQUEST_COUNT, retainedTraces, writtenEvents, actualPercentage
        );

        assertThat(writtenEvents % EVENTS_PER_TRACE).isZero();
        assertThat(mockingDetails(writer).getInvocations()).allSatisfy(invocation -> {
            TraceEvent event = invocation.getArgument(0);
            assertThat(event.getSampleWeight()).isEqualTo(100D / percentage);
        });
        if (percentage == 100) {
            assertThat(retainedTraces).isEqualTo(REQUEST_COUNT);
        } else {
            assertThat(actualPercentage).isBetween(percentage - 1.5D, percentage + 1.5D);
        }
    }

    @Test
    void shouldKeepWholeFailedTraceEvenWhenSuccessSamplingIsZero() {
        properties.getSampling().setSuccessPercentage(0);
        String traceId = "failed-trace";
        TraceContextHolder.start(
                traceId, null, sampler.shouldSample(traceId), sampler.successSampleWeight()
        );

        try (TraceSpan http = recorder.startSpan("HTTP", "HTTP", "POST /failed")) {
            recorder.record("REDIS", "GET failed cache", () -> null);
            recorder.record("MYSQL", "FailedMapper.select", () -> 1);
            recorder.record("RABBITMQ", "publish failed.queue", () -> true);
            http.failure("BusinessException", "模拟业务失败");
        }

        ArgumentCaptor<TraceEvent> captor = ArgumentCaptor.forClass(TraceEvent.class);
        verify(writer, times(EVENTS_PER_TRACE)).write(captor.capture());
        assertThat(captor.getAllValues()).allMatch(event -> event.getSampleWeight() == 1D);
    }
}
