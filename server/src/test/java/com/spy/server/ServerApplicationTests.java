package com.spy.server;

import com.spy.server.job.FullSync;
import com.spy.server.job.IncrementSync;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false",
        "observability.elasticsearch.enabled=false"
})
class ServerApplicationTests {

    // 上下文测试只验证 Bean 装配，不执行依赖 MySQL/Redis 的启动同步任务。
    @MockBean
    private FullSync fullSync;

    @MockBean
    private IncrementSync incrementSync;

    @Test
    void contextLoads() {
    }
}
