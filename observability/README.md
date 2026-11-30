# 去哪评链路监控

这套监控只使用 Elasticsearch 作为中心存储。Spring Boot 将结构化链路事件异步写入本地 `trace.json.log`，Filebeat 负责断点读取和 Bulk 批量发送，自研管理端通过后端只读接口查询 Elasticsearch。

## 数据流

```text
HTTP / Redis / MySQL / RabbitMQ
        -> TRACE_EVENT JSON
        -> Logback AsyncAppender
        -> server/logs/dianping-server/trace.json.log
        -> Filebeat
        -> dianping-trace-yyyy.MM.dd
        -> /api/monitor/*
        -> 管理端「链路监控」
```

## 1. Elasticsearch

本机已检测到：

```text
D:\software\Elasticsearch\elasticsearch-9.3.1
```

后台启动：

```powershell
powershell -ExecutionPolicy Bypass -File .\observability\start-elasticsearch.ps1
```

Elasticsearch 9.3.1 默认启用了 HTTPS 和身份认证。首次安装时控制台会输出 `elastic` 密码；如果已经遗忘，可以在 Elasticsearch 的 `bin` 目录使用官方密码重置命令。不要把密码提交到 `application-local.yml`。

当前终端设置密码：

```powershell
$env:ELASTICSEARCH_PASSWORD='你的 elastic 密码'
```

后端读取以下环境变量：

```text
ELASTICSEARCH_URL=https://localhost:9200
ELASTICSEARCH_USERNAME=elastic
ELASTICSEARCH_PASSWORD=...
ELASTICSEARCH_TRUST_ALL=true
```

`ELASTICSEARCH_TRUST_ALL` 仅方便本地自签名证书开发。正式部署应配置 CA 信任并关闭该选项。

## 2. Filebeat

当前 `D:\software` 下没有检测到 Filebeat。安装与 Elasticsearch 同主版本的 Windows Filebeat 后，建议解压到：

```text
D:\software\Filebeat\filebeat-9.3.1-windows-x86_64
```

也可以通过 `FILEBEAT_HOME` 指向其他目录。

检查配置：

```powershell
& "$env:FILEBEAT_HOME\filebeat.exe" test config -c .\observability\filebeat.yml
& "$env:FILEBEAT_HOME\filebeat.exe" test output -c .\observability\filebeat.yml
```

后台启动：

```powershell
powershell -ExecutionPolicy Bypass -File .\observability\start-filebeat.ps1
```

Filebeat配置使用 NDJSON 解析，每一行就是一个链路步骤；它按批次写 Elasticsearch，不会让业务线程逐条请求 ES。

## 3. 启动应用

本机 Maven Wrapper 当前可能读取系统中的 Java 8，请显式使用 JDK 21：

```powershell
$env:JAVA_HOME='D:\software\Java\jdk-21'
cd server
.\mvnw.cmd spring-boot:run
```

启动后访问普通接口即可产生链路日志。管理员登录后进入：

```text
/dashboard/admin/monitor
```

## 4. 状态含义

- `HEALTHY`：时间窗口内有真实调用，失败率和 P95 未越过阈值。
- `DEGRADED`：失败率达到 5%，或 Redis/MySQL/RabbitMQ 的 P95 超过对应阈值。
- `UNHEALTHY`：失败率达到 20%。
- `UNKNOWN`：时间窗口内没有真实调用，不能据此认定组件健康。

这是一套被动、业务视角的健康判断。它能说明真实请求经过组件时的表现，但不提供 Redis CPU、MySQL连接数或 RabbitMQ 精确队列深度等服务器级指标。

## 5. 高并发边界

- HTTP请求只记录一条根事件。
- MyBatis只记录实际 Mapper 查询/更新。
- Redis只埋点缓存、排行榜、GEO和秒杀 Lua 等关键路径。
- MQ记录发布、排队和消费。
- Trace异步队列为有界队列；写满时宁可丢弃链路事件，也不阻塞秒杀业务线程。
- 本地Trace文件保留7天、总容量上限2GB；Elasticsearch索引按天创建。

当前默认以“整条 Trace”为单位对成功链路采样，避免随机丢弃同一链路中的单个步骤。

## 6. 成功链路采样

现在默认对成功链路采样 10%，可以通过环境变量调整：

```powershell
$env:TRACE_SUCCESS_SAMPLE_PERCENTAGE='10'  # 支持 0-100
```

采样以 `traceId` 做确定性哈希，同一个链路中的 HTTP、Redis、MySQL 和 RabbitMQ 使用相同采样决定，避免出现只保留部分步骤的断链日志。当前 HTTP 或 MQ 执行段内只要有一个步骤失败，该段缓存的所有链路事件都会绕过成功采样并完整写出。

成功采样会在事件中写入 `sampleWeight`：10% 对应 10，50% 对应 2，100% 对应 1；异常事件固定为 1。监控聚合使用权重估算请求量，防止“成功日志采样、失败日志全留”导致页面失败率被放大。

自动化测试使用 10,000 条成功请求，每条固定包含 HTTP、Redis、MySQL、RabbitMQ 四个事件：

| 配置比例 | 实际保留链路 | 实际比例 | 写出事件数 | 未采样时事件数 |
| --- | ---: | ---: | ---: | ---: |
| 10% | 1,049 | 10.49% | 4,196 | 40,000 |
| 50% | 5,019 | 50.19% | 20,076 | 40,000 |
| 100% | 10,000 | 100.00% | 40,000 | 40,000 |

比例不会要求每 100 条机械保留固定条数，而是在请求量增大后趋近配置值。测试同时覆盖了 0% 成功采样下的失败链路，四个异常链路事件仍然全部写出。
