package com.spy.server.benchmark;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.core.FileAppender;
import com.spy.server.observability.config.ObservabilityProperties;
import com.spy.server.observability.trace.*;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.assertThat;

/** Real TraceRecorder/Writer and async file output; synthetic spans, no middleware calls. */
class LogQuantificationIT {
    @Test void quantifySamplingAndFailureRetention() throws Exception {
        Files.createDirectories(QuantificationSupport.OUTPUT);
        List<Map<String, Object>> results = new ArrayList<>();
        Logger logger = (Logger) LoggerFactory.getLogger(TraceEventWriter.TRACE_LOGGER_NAME);
        logger.detachAndStopAllAppenders(); logger.setAdditive(false); logger.setLevel(Level.INFO);
        for (int failurePercent : new int[]{0, 5}) {
            for (int percentage : new int[]{100, 50, 10}) {
                String name = "sampling-" + percentage + "-failures-" + failurePercent;
                Path file = QuantificationSupport.OUTPUT.resolve(name + ".ndjson");
                LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
                PatternLayoutEncoder encoder = new PatternLayoutEncoder();
                encoder.setContext(context); encoder.setPattern("%msg%n"); encoder.setCharset(java.nio.charset.StandardCharsets.UTF_8); encoder.start();
                FileAppender<ch.qos.logback.classic.spi.ILoggingEvent> output = new FileAppender<>();
                output.setContext(context); output.setName(name); output.setFile(file.toString());
                output.setAppend(false); output.setEncoder(encoder); output.start();
                AsyncAppender async = new AsyncAppender(); async.setContext(context); async.setName(name + "-async");
                async.setQueueSize(8192); async.setDiscardingThreshold(0); async.setNeverBlock(true);
                async.setMaxFlushTime(30000); async.addAppender(output); async.start(); logger.addAppender(async);
                ObservabilityProperties properties = new ObservabilityProperties();
                properties.getSampling().setSuccessPercentage(percentage);
                TraceSampler sampler = new TraceSampler(properties);
                TraceRecorder recorder = new TraceRecorder(new TraceEventWriter(QuantificationSupport.JSON), properties);
                AtomicInteger expectedEvents = new AtomicInteger();
                for (int i = 0; i < 10000; i++) {
                    String id = "sampling-trace-" + i;
                    boolean failed = i % 100 < failurePercent;
                    boolean sampled = sampler.shouldSample(id);
                    if (failed || sampled) expectedEvents.addAndGet(4);
                    TraceContextHolder.start(id, null, sampled, sampler.successSampleWeight());
                    try (TraceSpan root = recorder.startSpan("HTTP", "HTTP", "GET /benchmark/log")) {
                        recorder.record("REDIS", "GET synthetic cache", () -> "ok");
                        recorder.record("MYSQL", "synthetic select", () -> 1);
                        recorder.record("RABBITMQ", "synthetic publish", () -> true);
                        if (failed) root.failure("SyntheticFailure", "controlled test failure"); else root.success();
                    } finally { TraceContextHolder.clear(); }
                }
                logger.detachAppender(async); async.stop(); output.stop(); encoder.stop();
                List<String> lines = Files.readAllLines(file);
                int failedRoots = 0, roots = 0;
                for (String line : lines) {
                    var event = QuantificationSupport.JSON.readTree(line);
                    if (event.path("component").asText().equals("HTTP")) {
                        roots++;
                        if (event.path("status").asText().equals("FAILED")) failedRoots++;
                    }
                }
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("samplingPercent", percentage); result.put("failurePercent", failurePercent);
                result.put("generatedTraces", 10000); result.put("eventsPerTrace", 4);
                result.put("expectedEventsAfterSampling", expectedEvents.get()); result.put("writtenEvents", lines.size());
                result.put("retainedRoots", roots); result.put("retainedFailedRoots", failedRoots);
                result.put("fileBytes", Files.size(file)); result.put("asyncDroppedEvents", expectedEvents.get() - lines.size());
                results.add(result); QuantificationSupport.report("log-results.json", results);
                System.out.println("LOG_QUANTIFICATION " + QuantificationSupport.JSON.writeValueAsString(result));
                assertThat(lines).hasSize(expectedEvents.get());
                assertThat(failedRoots).isEqualTo(10000 * failurePercent / 100);
            }
        }
    }
}
