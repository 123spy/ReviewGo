package com.spy.server.benchmark;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.spy.server.controller.ShopController;
import com.spy.server.exception.BusinessException;
import com.spy.server.job.FullSync;
import com.spy.server.job.IncrementSync;
import com.spy.server.model.domain.*;
import com.spy.server.model.dto.shop.ShopQueryRequest;
import com.spy.server.mq.config.CouponOrderMqConfig;
import com.spy.server.mq.model.CouponOrderEvent;
import com.spy.server.mq.producer.CouponOrderEventProducer;
import com.spy.server.mq.service.MqConsumeRecordService;
import com.spy.server.service.*;
import jakarta.annotation.Resource;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.*;
import org.junit.jupiter.api.*;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

/** Only run with the dedicated local Redis/Rabbit nodes at 16379/15673.
 * Database fixtures are scoped by generated IDs; no queue purges or table-wide deletes.
 * Baseline reproduces the former SERIALIZED synchronous helper, not a tuned SQL endpoint.
 */
@ActiveProfiles("dev")
@SpringBootTest(properties = {
        "spring.data.redis.host=127.0.0.1", "spring.data.redis.port=16379", "spring.data.redis.database=0",
        "spring.rabbitmq.host=127.0.0.1", "spring.rabbitmq.port=15673",
        "spring.rabbitmq.username=guest", "spring.rabbitmq.password=guest", "spring.rabbitmq.virtual-host=/",
        "spring.rabbitmq.listener.simple.concurrency=8", "spring.rabbitmq.listener.simple.max-concurrency=8",
        "spring.rabbitmq.listener.simple.prefetch=20", "spring.datasource.hikari.maximum-pool-size=10",
        "observability.elasticsearch.enabled=false", "logging.level.root=ERROR",
        "logging.level.com.spy.server=ERROR", "debug=false",
        "mybatis-plus.configuration.log-impl=org.apache.ibatis.logging.nologging.NoLoggingImpl"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ProjectQuantificationIT {
    @MockBean FullSync fullSync;
    @MockBean IncrementSync incrementSync;
    @Resource ShopController controller;
    @Resource ShopService shops;
    @Resource CouponService coupons;
    @Resource CouponOrderService orders;
    @Resource RedisTemplate<String, Object> redis;
    @Resource DefaultRedisScript<Long> seckillScript;
    @Resource CouponOrderEventProducer producer;
    @Resource RabbitTemplate rabbit;
    @Resource JdbcTemplate jdbc;
    @Resource RabbitListenerEndpointRegistry listeners;
    @Resource PlatformTransactionManager transactions;
    @SpyBean MqConsumeRecordService consumeRecords;
    private final Set<String> consumedIds = ConcurrentHashMap.newKeySet();
    private final AtomicInteger deliveries = new AtomicInteger();
    private final List<Long> fixtures = new ArrayList<>();
    private final List<Map<String, Object>> results = new ArrayList<>();
    private static final int REQUESTS = 500, CONCURRENCY = 100;

    @BeforeEach void captureOwnedConsumeRecords() {
        doAnswer(inv -> {
            consumedIds.add(inv.getArgument(0));
            try { return inv.callRealMethod(); } finally { deliveries.incrementAndGet(); }
        }).when(consumeRecords).tryInsert(anyString(), anyString());
        listeners.start();
    }

    @Test @Order(0) void environment() throws Exception {
        Map<String,Object> info = new LinkedHashMap<>();
        info.put("java", System.getProperty("java.version")); info.put("os", System.getProperty("os.name"));
        info.put("processors", Runtime.getRuntime().availableProcessors());
        info.put("maxHeapBytes", Runtime.getRuntime().maxMemory());
        info.put("mysql", jdbc.queryForObject("SELECT VERSION()",String.class));
        info.put("shopRows",jdbc.queryForObject("SELECT COUNT(*) FROM shop WHERE isDelete=0",Long.class));
        info.put("consumerConcurrency",8);info.put("prefetch",20);info.put("mysqlPoolMaximum",10);
        info.put("redisPort",16379);info.put("rabbitPort",15673);
        QuantificationSupport.report("environment.json",info);
    }

    @AfterEach void cleanOnlyOwnedFixtures() {
        // Wait for active consumers before removing this run's fixtures.
        listeners.stop();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            for (long id : fixtures) {
                jdbc.update("DELETE FROM coupon_order WHERE couponId = ?", id);
                jdbc.update("DELETE FROM coupon WHERE id = ?", id);
            }
            for (String id : consumedIds) jdbc.update("DELETE FROM mq_consume_record WHERE msgId = ? AND bizType = 'COUPON_ORDER'", id);
        });
        for (long id : fixtures) redis.delete(List.of("coupon:stock:" + id, "coupon:user:" + id));
    }

    @Test @Order(1) void cacheComparison() throws Exception {
        Shop shop = shops.page(new Page<>(1, 1)).getRecords().getFirst();
        long id = shop.getId();
        var request = new ShopQueryRequest(); request.setPageSize(10);
        // JIT/pool/cache warm-up excluded from measurement.
        for (int i = 0; i < 30; i++) {
            shops.getShopVO(shops.getById(id), new MockHttpServletRequest());
            controller.getShopVOById(id, new MockHttpServletRequest());
            shops.listShopVOByPage(request, new MockHttpServletRequest());
            controller.listShopVOByPage(request, new MockHttpServletRequest());
        }
        // Check identical public response identity before timing.
        assertThat(controller.getShopVOById(id, new MockHttpServletRequest()).getData().getId()).isEqualTo(id);
        assertThat(controller.listShopVOByPage(request, new MockHttpServletRequest()).getData().getTotal())
                .isEqualTo(shops.listShopVOByPage(request, new MockHttpServletRequest()).getTotal());
        int cacheRequests = Integer.getInteger("benchmark.cache.requests", REQUESTS);
        for (int round = 1; round <= 3; round++) {
            int[] order = round % 2 == 1 ? new int[]{0,1,2,3} : new int[]{1,0,3,2};
            for (int mode : order) {
                String name = new String[]{"detail-mysql", "detail-redis-warm", "list-mysql", "list-redis-warm"}[mode];
                AtomicLong sql = new AtomicLong();
                Map<String,Object> row = QuantificationSupport.measure(name, cacheRequests, CONCURRENCY, n -> {
                    SqlCounter.current.set(sql);
                    try {
                        switch (mode) {
                            case 0 -> shops.getShopVO(shops.getById(id), new MockHttpServletRequest());
                            case 1 -> controller.getShopVOById(id, new MockHttpServletRequest());
                            case 2 -> shops.listShopVOByPage(request, new MockHttpServletRequest());
                            case 3 -> controller.listShopVOByPage(request, new MockHttpServletRequest());
                        }
                        return true;
                    } finally { SqlCounter.current.remove(); }
                });
                row.put("round", round); row.put("sqlStatements", sql.get()); results.add(row);
                QuantificationSupport.report("cache-results.json", results);
                assertThat(row.get("failed")).isEqualTo(0);
            }
        }
        // Empty-object cache: one known absent positive ID, warm vs direct DB misses.
        long absentId = Long.MAX_VALUE - 123;
        for (int mode = 0; mode < 2; mode++) {
            int selected = mode; AtomicLong sql = new AtomicLong();
            var row = QuantificationSupport.measure(mode == 0 ? "absent-mysql" : "absent-redis-cold-burst",
                    REQUESTS, CONCURRENCY, n -> {
                SqlCounter.current.set(sql);
                try {
                    if (selected == 0) return shops.getById(absentId) == null;
                    try { controller.getShopVOById(absentId, new MockHttpServletRequest()); return false; }
                    catch (BusinessException e) { return e.getCode() == 40400; }
                } finally { SqlCounter.current.remove(); }
            });
            row.put("sqlStatements", sql.get()); results.add(row);
            QuantificationSupport.report("cache-results.json", results);
            assertThat(row.get("failed")).isEqualTo(0);
        }
    }

    @Test @Order(2) void seckillComparison() throws Exception {
        // Small warm-up of both paths; fixture cleanup happens only after all consumption completes.
        Coupon warm = fixture(20);
        for (int i = 0; i < 10; i++) sync(warm, 8_000_000L+i);
        Coupon warmAsync = fixture(10);
        for (int i = 0; i < 10; i++) async(warmAsync, 8_000_000L+i);
        awaitOrders(warmAsync.getId(), 10);
        for (int round = 1; round <= 3; round++) {
            for (int mode : (round % 2 == 1 ? new int[]{0,1} : new int[]{1,0})) {
                Coupon coupon = fixture(REQUESTS);
                long begin = System.nanoTime();
                var row = QuantificationSupport.measure(mode == 0 ? "serialized-sync-mysql" : "redis-lua-rabbitmq-producer",
                        REQUESTS, CONCURRENCY, i -> mode == 0 ? sync(coupon, 9_000_000L+i) : async(coupon, 9_000_000L+i));
                long saved = awaitOrders(coupon.getId(), REQUESTS);
                double seconds = (System.nanoTime() - begin) / 1e9;
                row.put("round", round); row.put("stock", REQUESTS); row.put("savedOrders", saved);
                row.put("endToEndSeconds", seconds); row.put("endToEndOrdersPerSecond", saved / seconds);
                row.put("dbStockRemaining", coupons.getById(coupon.getId()).getStock());
                row.put("distinctBuyers", jdbc.queryForObject("SELECT COUNT(DISTINCT userId) FROM coupon_order WHERE couponId = ?", Long.class, coupon.getId()));
                results.add(row); QuantificationSupport.report("seckill-results.json", results);
                assertThat(row.get("failed")).isEqualTo(0); assertThat(saved).isEqualTo(REQUESTS);
                assertThat(row.get("dbStockRemaining")).isEqualTo(0);
                assertThat(row.get("distinctBuyers")).isEqualTo(500L);
            }
        }
        // Oversubscribed stock and repeated user checks exercise the actual Lua, not a Java simulation.
        Coupon over = fixture(100);
        var row = QuantificationSupport.measure("lua-oversubscription", 500, 100, i -> reserve(over.getId(), 7_000_000L+i) == 0);
        row.put("initialStock", 100); row.put("redisStockRemaining", redis.opsForValue().get("coupon:stock:" + over.getId()));
        results.add(row); assertThat(row.get("success")).isEqualTo(100);
        Coupon duplicate = fixture(100);
        var dup = QuantificationSupport.measure("lua-same-user", 500, 100, i -> reserve(duplicate.getId(), 7_999_999L) == 0);
        dup.put("initialStock",100); dup.put("redisStockRemaining",redis.opsForValue().get("coupon:stock:" + duplicate.getId()));
        results.add(dup); QuantificationSupport.report("seckill-results.json", results);
        assertThat(dup.get("success")).isEqualTo(1);
    }

    @Test @Order(3) void duplicateDelivery() throws Exception {
        Coupon coupon = fixture(20);
        List<String> ids = new ArrayList<>();
        for (int i=0;i<20;i++) {
            String id = java.util.UUID.randomUUID().toString(); ids.add(id);
            sendWithId(event(coupon.getId(), 6_000_000L+i), id);
        }
        assertThat(awaitOrders(coupon.getId(),20)).isEqualTo(20);
        for (int i=0;i<80;i++) sendWithId(event(coupon.getId(), 6_000_000L+i%20), ids.get(i%20));
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        while(deliveries.get()<100 && System.nanoTime()<deadline) Thread.sleep(100);
        long saved=orders.count(new QueryWrapper<CouponOrder>().eq("couponId",coupon.getId()));
        var row=new LinkedHashMap<String,Object>(); row.put("uniqueMessages",20); row.put("extraDeliveries",80);
        row.put("observedDeliveries",deliveries.get()); row.put("savedOrders",saved);
        row.put("remainingStock",coupons.getById(coupon.getId()).getStock());
        QuantificationSupport.report("duplicate-results.json",row);
        assertThat(deliveries.get()).isEqualTo(100); assertThat(saved).isEqualTo(20);
        assertThat(row.get("remainingStock")).isEqualTo(0);
    }

    @Test @Order(4) void documentIdempotencyBoundaries() throws Exception {
        Coupon coupon = fixture(10);
        CouponOrderEvent e = event(coupon.getId(), 6_999_998L);
        sendWithId(e, java.util.UUID.randomUUID().toString());
        assertThat(awaitOrders(coupon.getId(), 1)).isEqualTo(1);
        // A transport ID change currently bypasses message deduplication.
        sendWithId(e, java.util.UUID.randomUUID().toString());
        long saved = awaitOrders(coupon.getId(), 2);
        Coupon interrupted = fixture(10);
        String processingId = java.util.UUID.randomUUID().toString();
        consumeRecords.tryInsert(processingId, "COUPON_ORDER");
        int before = deliveries.get();
        sendWithId(event(interrupted.getId(), 6_999_997L), processingId);
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(deliveries.get()<=before && System.nanoTime()<deadline) Thread.sleep(50);
        long missing = orders.count(new QueryWrapper<CouponOrder>().eq("couponId", interrupted.getId()));
        QuantificationSupport.report("reliability-boundaries.json", Map.of(
                "sameBusinessEventDifferentMessageIds", 2, "ordersCreated", saved,
                "preexistingProcessingRecord", 1, "redeliveryObserved", deliveries.get()>before,
                "ordersForProcessingRecord", missing));
        // These are characterization assertions, not evidence that reliability is correct.
        assertThat(saved).isEqualTo(2);
        assertThat(deliveries.get()).isGreaterThan(before);
        assertThat(missing).isZero();
    }

    private void sendWithId(CouponOrderEvent event,String id) throws Exception {
        CorrelationData confirmation=new CorrelationData(java.util.UUID.randomUUID().toString());
        rabbit.convertAndSend(CouponOrderMqConfig.COUPON_ORDER_EXCHANGE,CouponOrderMqConfig.COUPON_ORDER_ROUTING_KEY,event,message->{
            message.getMessageProperties().setMessageId(id);
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);return message;
        },confirmation);
        assertThat(confirmation.getFuture().get(10,TimeUnit.SECONDS).isAck()).isTrue();
        assertThat(confirmation.getReturned()).isNull();
    }

    private Coupon fixture(int stock) {
        Coupon coupon = new Coupon();
        coupon.setShopId(shops.page(new Page<>(1,1)).getRecords().getFirst().getId());
        coupon.setTitle("quantification-"+java.util.UUID.randomUUID()); coupon.setDescription("isolated test fixture");
        coupon.setType(2); coupon.setPrice(BigDecimal.TEN); coupon.setDiscountPrice(BigDecimal.ONE);
        coupon.setStock(stock); coupon.setStatus(1); assertThat(coupons.save(coupon)).isTrue(); fixtures.add(coupon.getId());
        redis.opsForValue().set("coupon:stock:"+coupon.getId(),stock); return coupon;
    }

    private boolean sync(Coupon fixture,long userId) {
        synchronized (fixture) {
            Coupon current = coupons.getById(fixture.getId());
            if(current.getStock()<=0) return false;
            Coupon update=new Coupon(); update.setId(current.getId()); update.setStock(current.getStock()-1);
            if(!coupons.updateById(update)) return false;
            CouponOrder order=new CouponOrder(); order.setOrderNo(java.util.UUID.randomUUID().toString());
            order.setUserId(userId); order.setCouponId(current.getId()); order.setShopId(current.getShopId());
            order.setTotalAmount(current.getDiscountPrice()); order.setPayAmount(BigDecimal.ZERO);order.setStatus(0);
            return orders.save(order);
        }
    }

    private boolean async(Coupon coupon,long userId) {
        if(reserve(coupon.getId(),userId)!=0) return false;
        producer.sendCouponOrderSuccessEvent(event(coupon.getId(),userId)); return true;
    }
    private long reserve(long couponId,long userId) {
        Long value=redis.execute(seckillScript,List.of("coupon:stock:"+couponId,"coupon:user:"+couponId),Long.toString(userId));
        if(value==null) throw new IllegalStateException("null Lua result"); return value;
    }
    private CouponOrderEvent event(long couponId,long userId) {
        CouponOrderEvent e=new CouponOrderEvent();e.setCouponId(couponId);e.setUserId(userId);e.setEventTime(LocalDateTime.now());return e;
    }
    private long awaitOrders(long couponId,long expected) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(180), count;
        do {
            count=orders.count(new QueryWrapper<CouponOrder>().eq("couponId",couponId));
            if(count>=expected) { Thread.sleep(200); return count; }
            Thread.sleep(100);
        } while(System.nanoTime()<deadline);
        return count;
    }
    @TestConfiguration static class CounterConfiguration {
        @Bean SqlCounter sqlCounter(){return new SqlCounter();}
    }
    @Intercepts(@Signature(type=StatementHandler.class,method="prepare",args={Connection.class,Integer.class}))
    static class SqlCounter implements Interceptor {
        static final ThreadLocal<AtomicLong> current=new ThreadLocal<>();
        @Override public Object intercept(Invocation invocation) throws Throwable {
            AtomicLong count=current.get();if(count!=null)count.incrementAndGet();return invocation.proceed();
        }
    }
}
