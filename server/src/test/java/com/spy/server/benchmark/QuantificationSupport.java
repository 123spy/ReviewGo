package com.spy.server.benchmark;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Opt-in measurement utilities. Timing is method-level, not HTTP load testing. */
final class QuantificationSupport {
    static final Path OUTPUT = Path.of("target", "quantification");
    static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();

    static synchronized void report(String file, Object value) throws Exception {
        Files.createDirectories(OUTPUT);
        JSON.writerWithDefaultPrettyPrinter().writeValue(OUTPUT.resolve(file).toFile(), value);
    }

    @FunctionalInterface interface Action { boolean run(int index) throws Exception; }

    static Map<String, Object> measure(String name, int count, int concurrency, Action action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch ready = new CountDownLatch(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger next = new AtomicInteger(), success = new AtomicInteger(), failure = new AtomicInteger();
        AtomicReference<String> firstError = new AtomicReference<>();
        long[] nanos = new long[count];
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int worker = 0; worker < concurrency; worker++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try { start.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                    int i;
                    while ((i = next.getAndIncrement()) < count) {
                        long before = System.nanoTime();
                        try { if (action.run(i)) success.incrementAndGet(); else failure.incrementAndGet(); }
                        catch (Exception e) { failure.incrementAndGet(); firstError.compareAndSet(null, e.getClass().getSimpleName()); }
                        finally { nanos[i] = System.nanoTime() - before; }
                    }
                }));
            }
            if (!ready.await(20, TimeUnit.SECONDS)) throw new IllegalStateException("workers not ready");
            long before = System.nanoTime();
            start.countDown();
            for (Future<?> f : futures) f.get(240, TimeUnit.SECONDS);
            double seconds = (System.nanoTime() - before) / 1e9;
            Arrays.sort(nanos);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("scenario", name); result.put("requests", count); result.put("concurrency", concurrency);
            result.put("success", success.get()); result.put("failed", failure.get());
            result.put("elapsedSeconds", seconds); result.put("successfulOpsPerSecond", success.get() / seconds);
            result.put("avgMs", Arrays.stream(nanos).average().orElse(0) / 1e6);
            result.put("p50Ms", nanos[(int) Math.ceil(count * .50) - 1] / 1e6);
            result.put("p95Ms", nanos[(int) Math.ceil(count * .95) - 1] / 1e6);
            result.put("p99Ms", nanos[(int) Math.ceil(count * .99) - 1] / 1e6);
            result.put("firstErrorType", firstError.get());
            System.out.println("QUANTIFICATION " + JSON.writeValueAsString(result));
            return result;
        } finally {
            start.countDown(); pool.shutdownNow(); pool.awaitTermination(30, TimeUnit.SECONDS);
        }
    }
}
