package com.spy.server.benchmark;

import cn.hutool.core.lang.UUID;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.spy.server.model.domain.Coupon;
import com.spy.server.model.domain.CouponOrder;
import com.spy.server.model.domain.Shop;
import com.spy.server.mq.config.CouponOrderMqConfig;
import com.spy.server.mq.model.CouponOrderEvent;
import com.spy.server.mq.producer.CouponOrderEventProducer;
import com.spy.server.service.CouponOrderService;
import com.spy.server.service.CouponService;
import com.spy.server.service.ShopService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.context.ActiveProfiles;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@ActiveProfiles("dev")
@SpringBootTest(properties = {
        "logging.level.com.spy.server=warn",
        "logging.level.org.springframework.amqp=warn",
        "logging.level.org.mybatis=warn",
        "mybatis-plus.configuration.log-impl=org.apache.ibatis.logging.nologging.NoLoggingImpl",
        "spring.rabbitmq.listener.simple.concurrency=8",
        "spring.rabbitmq.listener.simple.max-concurrency=8",
        "spring.rabbitmq.listener.simple.prefetch=20"
})
class CouponSeckillBenchmarkIT {

    @Resource
    private CouponService couponService;

    @Resource
    private CouponOrderService couponOrderService;

    @Resource
    private ShopService shopService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private DefaultRedisScript<Long> seckillScript;

    @Resource
    private CouponOrderEventProducer couponOrderEventProducer;

    @Resource
    private RabbitAdmin rabbitAdmin;

    @Value("${benchmark.requests:1000}")
    private int requests;

    @Value("${benchmark.concurrency:100}")
    private int concurrency;

    @Value("${benchmark.stock:1000}")
    private int stock;

    @Value("${benchmark.await-seconds:60}")
    private int awaitSeconds;

    private final List<Long> createdCouponIds = new ArrayList<>();

    @BeforeEach
    void purgeQueues() {
        rabbitAdmin.purgeQueue(CouponOrderMqConfig.COUPON_ORDER_QUEUE, true);
        for (int retryRound = 1; retryRound <= CouponOrderMqConfig.MAX_RETRY_COUNT; retryRound++) {
            rabbitAdmin.purgeQueue(CouponOrderMqConfig.retryQueueName(retryRound), true);
        }
        rabbitAdmin.purgeQueue(CouponOrderMqConfig.COUPON_ORDER_DLX_QUEUE, true);
    }

    @AfterEach
    void cleanBenchmarkData() {
        for (Long couponId : createdCouponIds) {
            couponOrderService.remove(new QueryWrapper<CouponOrder>().eq("couponId", couponId));
            couponService.removeById(couponId);
            redisTemplate.delete("coupon:stock:" + couponId);
            redisTemplate.delete("coupon:user:" + couponId);
        }
        purgeQueues();
    }

    @Test
    void benchmarkSyncMysqlVsRedisLuaRabbitMq() throws Exception {
        int actualStock = Math.min(stock, requests);

        Coupon syncCoupon = createBenchmarkCoupon(actualStock);
        Metrics syncMetrics = runConcurrent("sync-mysql", requests, concurrency,
                userId -> submitSynchronously(syncCoupon.getId(), userId));

        Coupon asyncCoupon = createBenchmarkCoupon(actualStock);
        redisTemplate.opsForValue().set("coupon:stock:" + asyncCoupon.getId(), actualStock);
        redisTemplate.delete("coupon:user:" + asyncCoupon.getId());
        Metrics asyncRequestMetrics = runConcurrent("redis-lua-rabbitmq", requests, concurrency,
                userId -> submitByRedisLuaAndRabbitMq(asyncCoupon.getId(), userId));
        long endToEndStart = asyncRequestMetrics.startedAtNanos();
        long savedOrders = awaitOrderCount(asyncCoupon.getId(), asyncRequestMetrics.success(), awaitSeconds);
        long endToEndCostMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - endToEndStart);
        Metrics asyncEndToEndMetrics = asyncRequestMetrics.withEndToEnd(savedOrders, endToEndCostMs);

        System.out.println();
        System.out.println("========== Coupon Seckill Benchmark ==========");
        System.out.println("requests=" + requests + ", concurrency=" + concurrency + ", stock=" + actualStock);
        System.out.println(syncMetrics.toReportLine());
        System.out.println(asyncEndToEndMetrics.toReportLine());
        System.out.println("request_latency_improvement="
                + ratio(syncMetrics.totalCostMs(), asyncRequestMetrics.totalCostMs()) + "x");
        System.out.println("request_qps_improvement="
                + ratio(asyncRequestMetrics.qps(), syncMetrics.qps()) + "x");
        System.out.println("==============================================");
        System.out.println();
    }

    private Coupon createBenchmarkCoupon(int stock) {
        Shop shop = shopService.page(new Page<>(1, 1)).getRecords().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("shop table is empty, run sql/init_data.sql first"));

        Coupon coupon = new Coupon();
        coupon.setShopId(shop.getId());
        coupon.setTitle("benchmark-seckill-" + System.currentTimeMillis());
        coupon.setDescription("benchmark only");
        coupon.setType(2);
        coupon.setPrice(BigDecimal.TEN);
        coupon.setDiscountPrice(BigDecimal.ONE);
        coupon.setStock(stock);
        coupon.setStatus(1);
        couponService.save(coupon);
        createdCouponIds.add(coupon.getId());
        return coupon;
    }

    private boolean submitSynchronously(Long couponId, Long userId) {
        synchronized (("benchmark-sync-" + couponId).intern()) {
            Coupon coupon = couponService.getById(couponId);
            if (coupon == null || coupon.getStock() == null || coupon.getStock() <= 0) {
                return false;
            }
            Coupon update = new Coupon();
            update.setId(couponId);
            update.setStock(coupon.getStock() - 1);
            if (!couponService.updateById(update)) {
                return false;
            }

            CouponOrder order = new CouponOrder();
            order.setOrderNo(UUID.randomUUID().toString());
            order.setUserId(userId);
            order.setShopId(coupon.getShopId());
            order.setCouponId(couponId);
            order.setTotalAmount(coupon.getDiscountPrice());
            order.setPayAmount(BigDecimal.ZERO);
            order.setStatus(0);
            return couponOrderService.save(order);
        }
    }

    private boolean submitByRedisLuaAndRabbitMq(Long couponId, Long userId) {
        Long result = redisTemplate.execute(
                seckillScript,
                Arrays.asList("coupon:stock:" + couponId, "coupon:user:" + couponId),
                userId.toString()
        );
        if (result == null || result != 0) {
            return false;
        }

        CouponOrderEvent event = new CouponOrderEvent();
        event.setCouponId(couponId);
        event.setUserId(userId);
        event.setEventTime(LocalDateTime.now());
        event.setRetryCount(0);
        couponOrderEventProducer.sendCouponOrderSuccessEvent(event);
        return true;
    }

    private Metrics runConcurrent(String name, int totalRequests, int concurrency, SubmitAction action) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        CountDownLatch ready = new CountDownLatch(totalRequests);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(totalRequests);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicReference<Throwable> firstError = new AtomicReference<>();
        long[] latencies = new long[totalRequests];

        for (int i = 0; i < totalRequests; i++) {
            final int index = i;
            final long userId = 10_000_000L + i;
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    long begin = System.nanoTime();
                    boolean ok = action.submit(userId);
                    latencies[index] = System.nanoTime() - begin;
                    if (ok) {
                        success.incrementAndGet();
                    } else {
                        failed.incrementAndGet();
                    }
                } catch (Throwable e) {
                    firstError.compareAndSet(null, e);
                    failed.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await(30, TimeUnit.SECONDS);
        long startedAt = System.nanoTime();
        start.countDown();
        done.await(5, TimeUnit.MINUTES);
        long totalCostMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        executor.shutdownNow();

        Throwable error = firstError.get();
        if (error != null) {
            throw new IllegalStateException("benchmark failed in scenario: " + name, error);
        }

        return Metrics.of(name, totalRequests, success.get(), failed.get(), totalCostMs, startedAt, latencies);
    }

    private long awaitOrderCount(Long couponId, long expected, int awaitSeconds) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(awaitSeconds);
        long count;
        do {
            count = couponOrderService.count(new QueryWrapper<CouponOrder>().eq("couponId", couponId));
            if (count >= expected) {
                return count;
            }
            Thread.sleep(200);
        } while (System.nanoTime() < deadline);
        return count;
    }

    private static String ratio(double a, double b) {
        if (b == 0) {
            return "N/A";
        }
        return String.format("%.2f", a / b);
    }

    @FunctionalInterface
    private interface SubmitAction {
        boolean submit(Long userId);
    }

    private record Metrics(
            String name,
            int requests,
            int success,
            int failed,
            long totalCostMs,
            long startedAtNanos,
            double avgMs,
            double p50Ms,
            double p95Ms,
            double p99Ms,
            long endToEndSavedOrders,
            long endToEndCostMs
    ) {
        static Metrics of(String name, int requests, int success, int failed,
                          long totalCostMs, long startedAtNanos, long[] latencies) {
            long[] used = Arrays.stream(latencies).filter(item -> item > 0).sorted().toArray();
            double avgMs = Arrays.stream(used).average().orElse(0) / 1_000_000.0;
            return new Metrics(
                    name,
                    requests,
                    success,
                    failed,
                    totalCostMs,
                    startedAtNanos,
                    avgMs,
                    percentile(used, 0.50),
                    percentile(used, 0.95),
                    percentile(used, 0.99),
                    -1,
                    -1
            );
        }

        Metrics withEndToEnd(long savedOrders, long costMs) {
            return new Metrics(name, requests, success, failed, totalCostMs, startedAtNanos,
                    avgMs, p50Ms, p95Ms, p99Ms, savedOrders, costMs);
        }

        double qps() {
            if (totalCostMs <= 0) {
                return 0;
            }
            return success * 1000.0 / totalCostMs;
        }

        String toReportLine() {
            String endToEnd = endToEndCostMs < 0
                    ? ""
                    : String.format(", endToEndSavedOrders=%d, endToEndCostMs=%d",
                    endToEndSavedOrders, endToEndCostMs);
            return String.format(
                    "%s: requests=%d, success=%d, failed=%d, requestCostMs=%d, qps=%.2f, avgMs=%.2f, p50Ms=%.2f, p95Ms=%.2f, p99Ms=%.2f%s",
                    name, requests, success, failed, totalCostMs, qps(), avgMs, p50Ms, p95Ms, p99Ms, endToEnd
            );
        }

        private static double percentile(long[] sortedNanos, double percentile) {
            if (sortedNanos.length == 0) {
                return 0;
            }
            int index = (int) Math.ceil(percentile * sortedNanos.length) - 1;
            index = Math.max(0, Math.min(index, sortedNanos.length - 1));
            return sortedNanos[index] / 1_000_000.0;
        }
    }
}
