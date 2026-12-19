# 测试记录 - Redis 缓存与限流（成员四）

## 1. 测试环境

| 项目 | 版本 / 说明 |
| --- | --- |
| 操作系统 | Windows 11（本地） |
| JDK | JDK 24（项目 `maven.compiler.target` 为 17，编译通过；运行仅有模块访问警告） |
| Maven | 3.9.9（本地解压版，仓库 `C:\Users\19081\.m2\repository`） |
| 后端 | Spring Boot 3.5.6，Spring Data Redis（Lettuce 6.6.0） |
| Redis | 本地 Windows 移植版 Redis 5.0.14，默认 `127.0.0.1:6379`，无密码；Compose 镜像 `redis:7-alpine`（宿主 6378 → 容器 6379） |
| 数据库 | MySQL 8.0.28（本机 `127.0.0.1:3306`，库 `ai_student_job_agent`），后端直连真实库启动联调 |
| 容器环境 | 本机无 Docker；以本机 MySQL 实例 + 本机 Redis 启动后端做端到端真实接口联调（非 Compose 容器） |
| 分支 | `feature/redis`，基线合并最新 `origin/main` |

## 2. 自动化验证结果

### 2.1 Redis 基础组件单测（9 例，全部通过）

`mvn -Dtest="RedisCacheServiceTest,RedisRateLimiterTest" test`

| 测试类 | 用例 | 验证内容 | 结果 |
| --- | --- | --- | --- |
| RedisCacheServiceTest | getReturnsCachedValue | 命中时返回缓存对象，不回源 | 通过 |
| RedisCacheServiceTest | getReturnsNullOnRedisFailure | Redis 异常时返回 null，由调用方回源，不抛出阻断 | 通过 |
| RedisCacheServiceTest | getOrLoadFillsBackOnCacheMiss | 未命中时回源加载并回填缓存 | 通过 |
| RedisCacheServiceTest | getOrLoadUsesCacheHitAndDoesNotReload | 命中缓存时不再执行回源 loader | 通过 |
| RedisCacheServiceTest | evictDelegatesToTemplate | 失效操作正确委托 RedisTemplate 删除 | 通过 |
| RedisRateLimiterTest | allowedWhenScriptReturnsOne | Lua 脚本返回 1 时放行 | 通过 |
| RedisRateLimiterTest | rejectedWhenScriptReturnsZero | Lua 脚本返回 0 时拒绝 | 通过 |
| RedisRateLimiterTest | failOpenWhenRedisDown | Redis 故障时限流按放行处理（fail-open） | 通过 |
| RedisRateLimiterTest | checkAllowedThrowsRateLimitedWhenExceeded | 超限抛出 `RATE_LIMITED`（429）业务异常 | 通过 |

### 2.2 验证码 / 邮箱码凭证接入单测（16 例，全部通过）

`mvn -Dtest="CaptchaServiceImplTest,EmailCodeServiceImplTest" test`

| 测试类 | 覆盖内容 | 结果 |
| --- | --- | --- |
| CaptchaServiceImplTest | 发码仅存 HMAC 哈希、写 DB 审计并写 Redis 凭证；过期/已消费/超次不可用；跨场景拒绝；一次性不可复用；达上限消费；序列码不回显答案；Redis 命中通过即删 key；Redis 命中错误回写尝试次数 | 通过 |
| EmailCodeServiceImplTest | 发 6 位码仅存哈希、写 DB 审计并写 Redis 凭证；过期/超次/用途不匹配拒绝；一次性不可复用；60 秒重发间隔；Redis 命中通过即删 key；Redis 命中错误回写剩余次数 | 通过 |

### 2.3 全量回归

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 后端编译 | `mvn -q compile -DskipTests` | 通过（exit=0） |
| 全量测试 | `mvn test` | **Tests run: 255, Failures: 0, Errors: 0, Skipped: 0**，BUILD SUCCESS |

## 3. 真实后端端到端联调（本机 MySQL + Redis）

后端以本机 MySQL 8.0.28（3306，库 `ai_student_job_agent`）+ 本机 Redis 5.0.14（6379）启动，Tomcat 8080，`Started JobAgentApplication`；通过真实 HTTP 接口验证 Redis 主链路。连接所需 DB/JWT/HMAC 凭证均由环境变量临时注入，未入库。

| 场景 | 接口 / 操作 | 预期行为 | 实测结果 |
| --- | --- | --- | --- |
| 图形码凭证写入 | `POST /api/v1/auth/captcha`（scene=LOGIN） | 凭证写 Redis，JSON 带 `@class` 类型信息，TTL 3 分钟抖动 | 通过：`jobagent:captcha:challenge:<uuid>` 写入，`@class=...CaptchaCredential`，TTL≈163s |
| 图形码错误回写 | 错误答案 `POST /api/v1/auth/login` | Redis 命中，`attemptCount+1` 回写，不删 key，返回验证码错误 | 通过：400，Redis `attemptCount=1`、`consumed=false`；DB 审计行未被主校验路径改动 |
| 图形码一次性消费 | 正确答案登录 | 校验通过即 evict Redis key，颁发 JWT，凭证不可复用 | 通过：200 + JWT（student_demo/STUDENT），Redis key 已清除（GET 为空） |
| 公司下拉回填 | `GET /api/v1/jobs/companies`（HR 登录） | 首次未命中回源 DB 并回填缓存 | 通过：返回 9 家企业，Redis `jobagent:job:companies` 写入，元素带 `@class=...CompanyOption` |
| 公司下拉命中 | 第二次 `GET /api/v1/jobs/companies` | 命中缓存，不再回源 DB | 通过：返回 9 家，读回 `CompanyOption` 字段正常 |
| 邮箱码凭证写入 | 图形码 scene=EMAIL_CODE 校验通过后 `POST /api/v1/auth/email-code` | 凭证写 Redis，JSON 带 `@class`，TTL 5 分钟 | 通过：`jobagent:email:code:<emailHash>:REGISTER` 写入，`@class=...EmailCodeCredential`；接口 503 仅因本机未配置 SMTP（`DisabledEmailCodeSender`），非 Redis 问题 |
| 图形码限流 | 连续 `POST /api/v1/auth/captcha` | 窗口 1 分钟 10 次，超限返回 429 | 通过：前 10 次 200，第 11、12 次 429；限流计数=12，TTL=59s |

> 联调中修复的序列化缺陷：早期 `RedisConfig` 复用 Spring 全局 ObjectMapper，该 mapper 未激活默认类型信息，导致 Redis 内 JSON 不带 `@class`、读取时无法还原 POJO 而被降级走 DB 兜底。改为 `GenericJackson2JsonRedisSerializer` 无参构造（内部自带类型信息与时间模块）后，凭证与缓存 VO 往返正常。

## 4. 本地 Redis 链路实测（临时冒烟）

使用本地临时 Redis 实例（`127.0.0.1:6379`）对缓存门面与限流器做过链路级验证，临时冒烟测试类与临时数据已清理，不在仓库内：

| 场景 | 预期行为 | 实测结果 |
| --- | --- | --- |
| 缓存回填 | 首次查询未命中 → 回源数据库 → 写入缓存 | 通过 |
| 缓存命中 | 第二次查询命中缓存，不再回源数据库 | 通过 |
| 空结果占位 | 不存在的数据写入短 TTL 空占位，避免反复穿透 | 通过 |
| 限流阈值 | 窗口内未超阈值放行，达到阈值后下一次请求被拒绝 | 通过 |
| 限流异常映射 | 拒绝时返回 `429 请求过于频繁，请稍后再试` | 通过 |
| 故障降级 | Redis 不可用时缓存读取回源 null、限流放行，主流程不阻断 | 通过 |
| 图形码凭证序列化往返 | 写入凭证 → 读回类型正确、字段一致（哈希/场景/次数/过期/消费标记），通过即删 key | 通过（真实实例） |
| 邮箱码凭证序列化往返 | 写入凭证（含 `userId=null`）→ 读回字段一致，清除 key | 通过（真实实例） |
| 错误尝试回写 | 失败一次后 `attemptCount+1` 回写 Redis，读回持久化生效 | 通过（真实实例） |
| 原生 TTL 过期 | 短 TTL key 到期后自动清除，读取返回 null | 通过（真实实例） |

## 5. 设计要点对照分工要求

| 分工项 | 实现位置 / 做法 |
| --- | --- |
| Redis 接入 | `common/redis/RedisConfig`（String key + JSON value 序列化）、`RedisCacheService` 缓存门面、`RedisRateLimiter` Lua 固定窗口限流器；`spring-data-redis` 依赖与 `spring.data.redis` 配置、Compose `redis:7-alpine` 服务 |
| 热点数据缓存 | 字典运行时/字典项、岗位公司下拉走旁路缓存（`DictionaryServiceImpl`、`JobServiceImpl`） |
| 验证码 / 限流分布式存储 | 限流维度：`captcha` 10 次、`email-code` 5 次、`register` 10 次、`login` 20 次，窗口 1 分钟，按客户端 IP 维度；图形码（3 分钟）、邮箱码（5 分钟）凭证存 Redis，仅存哈希、场景/用途、尝试次数、过期与消费标记 |
| 缓存过期策略 | 字典/公司下拉 30 分钟 TTL；验证码 3 分钟、邮箱码 5 分钟；空占位 1 分钟；TTL 带 20% 随机抖动 |
| 缓存与数据库同步 | 旁路缓存 + 写后失效：字典增删改后清除对应缓存；MySQL 仍为业务主数据源；验证码 DB 表保留审计留痕与兜底记录 |
| 缓存穿透 | 空结果短 TTL 占位 |
| 缓存击穿 | 未命中回填使用短互斥锁，降低热点 key 并发重建风险 |
| 缓存雪崩 | TTL 随机抖动，避免同批缓存同时过期 |
| 故障降级 | 读缓存异常返回 null 回源；限流异常 fail-open；验证码凭证 Redis 未命中回源 DB 兜底 |

## 6. 未覆盖与边界

- 本机库未初始化字典表（`dict_type` / `dict_item`），字典旁路缓存未能在本机 DB 上回填实测；字典缓存代码路径与公司下拉同构，由单测覆盖。公司下拉缓存已在真实后端 + 本机 MySQL 上完成回填与命中验证。
- 邮箱码在真实后端只验证了凭证写入 Redis；其读取命中、一次性消费、错误回写链路与图形码同构，由单测 Mock 覆盖。本机未配置 SMTP 账号，邮箱发送走 `DisabledEmailCodeSender`，接口返回 503。
- Redis 主校验路径下，DB 审计行不回写 `consumed_at`（方案 A：Redis 为主校验与一次性消费，DB 仅留原始审计与故障兜底）；凭证已随 Redis key 删除，不可复用。
- 本机 ES（9200）、Kafka（9092）未启动，后端仅告警容忍；`notification_outbox` 表缺失告警属成员五通知模块，不在成员四范围。
- 公司参考数据在本仓库只有查询、无运行期增删改入口（由 SQL 初始化），岗位公司下拉缓存仅靠 30 分钟 TTL 过期，未做写后主动清除；字典缓存做了写后失效。
- 会话、登录失败锁定仍保留在数据库表，未迁移到 Redis；本次 Redis 仅承担缓存、限流计数与验证码凭证状态。
- 所有真实密码、密钥、SMTP 授权码均通过环境变量注入，未提交到仓库。
