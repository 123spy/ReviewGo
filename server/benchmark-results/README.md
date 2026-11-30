# 简历量化测试：运行方式与口径

这些测试验证当前代码，不实现规划中的 Stream、文件任务备份、Caffeine/Resilience4j 或监控拆分。

## 安全边界

- `ProjectQuantificationIT` 固定连接本机独立 Redis 16379、RabbitMQ 15673，请只在专用的空测试节点运行。
- MySQL 沿用 dev 配置。缓存测试只读现有店铺；订单测试插入 `quantification-*` 临时券、对应订单与消费记录，然后按本次精确 ID 清理。不要在生产数据库运行。
- 禁用启动 GEO 全量/增量同步，避免修改现有索引。
- 不调用旧 `CouponSeckillBenchmarkIT`：旧脚本会清空业务队列，并且线程准备屏障数量设置为请求总量，存在无效等待。
- 不关闭用户原有 MySQL，不清空数据库或业务队列。TTL 测试只删除本次 UUID 命名的队列。
- 原始文件输出在 `target/quantification/`；需要长期保存的 JSON 和报告放入日期目录，避免 `mvn clean` 删除证据。

## 启动独立测试中间件（PowerShell）

在 server 目录执行。RabbitMQ 测试节点使用单独节点名、数据目录、端口；需要已安装的 Java 21、Redis 和 RabbitMQ。

```powershell
$benchDir = New-Item -ItemType Directory -Force -Path 'target/quantification-runtime'
Start-Process -FilePath 'D:\software\Redis\Redis-x64-5.0.14.1\redis-server.exe' -ArgumentList '--port 16379 --bind 127.0.0.1 --appendonly no --save ""' -WorkingDirectory $benchDir.FullName -WindowStyle Hidden
$env:ERLANG_HOME = 'D:\software\Erlang OTP'
$env:RABBITMQ_NODENAME = 'quantification@localhost'
$env:RABBITMQ_NODE_PORT = '15673'
$env:RABBITMQ_DIST_PORT = '25673'
$env:RABBITMQ_BASE = 'D:\software\RabbitMQ\quantification-runtime'
$env:RABBITMQ_ENABLED_PLUGINS_FILE = 'D:\software\RabbitMQ\quantification-runtime\enabled_plugins'
& 'D:\software\RabbitMQ\rabbitmq_server-4.1.7\sbin\rabbitmq-server.bat' -detached
```

确认 16379、15673 开始监听后运行测试。测试 Redis 没有开启持久化，所以结果不能用于证明 Redis 崩溃后的任务恢复能力。

```powershell
$env:JAVA_HOME = 'D:\software\Java\jdk-21'
& 'D:\software\maven\apache-maven-3.9.11\bin\mvn.cmd' '-Dtest=LogQuantificationIT,ProjectQuantificationIT,RetryDelayQuantificationIT' '-Dbenchmark.cache.requests=10000' test
```

只运行日志试验无需启动中间件：`-Dtest=LogQuantificationIT`。

只复测缓存及幂等边界：`'-Dtest=ProjectQuantificationIT#environment+cacheComparison+documentIdempotencyBoundaries' '-Dbenchmark.cache.requests=10000'`。

测试结束后仅停止本次专用节点：

```powershell
& 'D:\software\Redis\Redis-x64-5.0.14.1\redis-cli.exe' -p 16379 shutdown nosave
& 'D:\software\RabbitMQ\rabbitmq_server-4.1.7\sbin\rabbitmqctl.bat' -n quantification@localhost stop
```

## 测量边界

1. 缓存测试直接调用真实 Controller/Service、Redis/MySQL，统计 `StatementHandler.prepare` 执行次数。匿名访问，同一家店、同一页10家店的热缓存，不含 HTTP、网络、鉴权过滤器和真实流量分布。MySQL 基线保留相同展示对象组装流程。
2. 每组进行预热，三轮交替先后顺序，保留各轮结果。短突发测试不能推断持续峰值容量，建议简历优先写 SQL 减少比例。
3. 订单同步基线复现旧脚本的“同券互斥锁内逐笔查询、更新、插入”。这是串行同步辅助方法，未加完整事务、不是优化后的同步实现。
4. 异步基线调用真实秒杀 Lua、真实生产者、真实 RabbitMQ 和生产消费者，但绕过 HTTP/登录/控制器锁。统计的提交速率不能写成线上接口 QPS。消费者配置为8、prefetch 20、连接池10，与默认配置不同。
5. 异步提交完成不代表 Publisher Confirm 完成。通过实际 MySQL 订单数、不同买家数与剩余库存核验落库，端到端耗时另列，包含线程创建和100ms轮询/200ms稳定等待开销。
6. 日志测试产生固定10,000条合成链路、每条4个事件，执行真实采样器、序列化和异步文件写入。Redis/MySQL/MQ span 内是固定返回值，并非真实业务压测。落盘行数、UTF-8字节数、错误根链路数均从实际文件读取。不测 ES 压缩后索引大小或查询速度。
7. TTL 测试在独立临时队列上复用生产配置中的5级TTL，每级1个消息并行计时、50ms轮询观察，不是完整业务连续重试试验，也不证明 Broker 崩溃后不丢失。
8. 幂等测试区分相同 messageId 重投和业务相同但 messageId 不同；`documentIdempotencyBoundaries` 是已知风险的复现断言，测试通过不代表风险已修复。

## 未实现能力的后续验收指标

| 能力 | 需要测什么 | 必须记录的边界 |
|---|---|---|
| Caffeine＋熔断降级 | Redis断开前后成功率、P95、熔断耗时、回源并发峰值、本地缓存实际内存 | 热缓存/冷缓存、单实例/多实例、数据库压力 |
| Redis Stream缓冲 | 停MQ时受理量、占用内存、达到阈值后的拒绝数、补发及清空时间 | AOF策略、剩余库存、重复事件、恢复后的新流量 |
| 文件备份 | 已确认持久化条数、进程强退后的可恢复数、重复重放数、磁盘满行为 | 刷盘方式、写入/库存预占之间的原子性、主机丢失 |
| 独立监控/心跳 | 主进程停止时监控可用率、首次异常和正式告警时间、恢复识别时间 | 网络不可达不等于进程崩溃、ES独立故障 |
| 布隆过滤器 | 不存在ID拦截率、误判率、数据库回源次数 | 当前实现未发现，不写已完成 |
| 日志压缩 | 同一批真实日志压缩前后字节数、CPU与写入耗时 | 当前滚动文件没有启用 `.gz`，不能把采样结果当压缩收益 |
