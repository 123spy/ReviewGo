package com.spy.server.benchmark;

import com.spy.server.mq.config.CouponOrderMqConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;

/** Real broker TTL measurement using disposable queues carrying the production TTL values. */
class RetryDelayQuantificationIT {
    @Test void measureFiveRetryLevels() throws Exception {
        CachingConnectionFactory cf = new CachingConnectionFactory("127.0.0.1",15673);
        cf.setUsername("guest"); cf.setPassword("guest");
        RabbitAdmin admin = new RabbitAdmin(cf); RabbitTemplate rabbit = new RabbitTemplate(cf);
        String prefix = "quantification-ttl-" + UUID.randomUUID();
        List<String> owned = new ArrayList<>();
        List<Map<String,Object>> results = new ArrayList<>();
        long[] starts = new long[5]; boolean[] received = new boolean[5];
        var topology = new CouponOrderMqConfig().couponOrderRetryTopology();
        try {
            for (int round=1;round<=5;round++) {
                String input=prefix+"-in-"+round, output=prefix+"-out-"+round;
                org.springframework.amqp.core.Queue source=topology.getDeclarablesByType(org.springframework.amqp.core.Queue.class).get(round-1);
                int ttl=((Number)source.getArguments().get("x-message-ttl")).intValue();
                admin.declareQueue(new org.springframework.amqp.core.Queue(output,false)); owned.add(output);
                admin.declareQueue(QueueBuilder.nonDurable(input).ttl(ttl).deadLetterExchange("").deadLetterRoutingKey(output).build()); owned.add(input);
                starts[round-1]=System.nanoTime();
                rabbit.send("",input,new Message(new byte[]{(byte)round}));
            }
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(45);
            while(results.size()<5 && System.nanoTime()<deadline) {
                for(int round=1;round<=5;round++) {
                    if(received[round-1]) continue;
                    Message msg=rabbit.receive(prefix+"-out-"+round);
                    if(msg!=null) {
                        double ms=(System.nanoTime()-starts[round-1])/1e6;
                        received[round-1]=true;
                        results.add(Map.of("round",round,"configuredMs",CouponOrderMqConfig.retryDelayMs(round),"observedMs",ms));
                        assertThat(msg.getBody()[0]).isEqualTo((byte)round);
                        assertThat(ms).isGreaterThanOrEqualTo(CouponOrderMqConfig.retryDelayMs(round)-100D);
                    }
                }
                Thread.sleep(50);
            }
            QuantificationSupport.report("retry-delay-results.json",results);
            assertThat(results).hasSize(5);
        } finally {
            for(String queue:owned)admin.deleteQueue(queue);
            cf.destroy();
        }
    }
}
