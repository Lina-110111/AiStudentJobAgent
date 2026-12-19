# 集中式日志 ELK（成员2：文件安全与日志）

主 compose 已具备 Elasticsearch（含 IK 分词，9200）。本目录是**可选叠加层**，补上
Logstash + Filebeat + Kibana，形成完整的「采集 → 解析 → 存储 → 检索」链路。

## 一键启动

```bash
# 首次或改动 ELK 配置后
docker compose -f docker-compose.yml -f deploy/elk/docker-compose.elk.yml up -d

# 只看 ELK 三个服务的状态
docker compose -f docker-compose.yml -f deploy/elk/docker-compose.elk.yml ps logstash filebeat kibana
```

不加 `-f deploy/elk/docker-compose.elk.yml` 时行为与原来完全一致，ELK 不会启动。

## 访问地址（与主 compose 端口约定保持一致）

| 服务 | 宿主端口 | 地址 |
| --- | --- | --- |
| Kibana | 5601（`KIBANA_HOST_PORT` 可改） | http://localhost:5601 |
| Logstash Beats 输入 | 5044（`LOGSTASH_BEATS_PORT` 可改） | — |
| Elasticsearch | 9200（主 compose 已占用） | http://localhost:9200 |

## 链路

```
backend 容器（logback 写 /app/logs/backend.log）
   ↓  命名卷 backend_logs（主 compose 已挂载）
Filebeat（多行合并：异常栈不断行）
   ↓  Beats 5044
Logstash（grok 解析 level / thread / traceId / logger）
   ↓
Elasticsearch（索引 jobagent-logs-YYYY.MM.dd）
   ↓
Kibana（按 traceId 检索一次请求的全链路日志）
```

## Kibana 里的三条常用检索

1. 按请求追一条链路：`traceId : "9f2c4a1b8e5d4f6a"`（TraceIdFilter 会把前端响应头
   `X-Trace-Id` 和日志里的 `[traceId]` 对齐，页面报错可直接拿这个值来查）。
2. 只看错误：`level : "ERROR"`，再按 `logger` 聚合看是哪个模块在报。
3. 找某个用户的操作：操作日志在 MySQL 的 `auth_operation_log` 表（AOP 写入），
   这里记录的是运行日志；两者用同一个 `traceId` 关联。

## 首次使用

1. 打开 http://localhost:5601 ，首次会提示创建数据视图（Data View）。
2. 名称填 `jobagent-logs-*`，时间字段选 `@timestamp`，保存。
3. 进入 Discover 即可看到 backend 的运行日志。

## 注意

- 日志文件按天 + 50MB 轮转，保留 14 天、总量上限 2GB（见 `backend/src/main/resources/logback-spring.xml`）。
- Logstash 关闭了自建索引模板（`manage_template => false`），不会覆盖成员3 的 IK 检索模板。
- 生产环境如需控制磁盘，可在 Kibana 里给 `jobagent-logs-*` 配 ILM 删除策略。
