# 测试记录 - AI 面试训练模块（成员5）

> 对应分支：`feature/ai-interview`　记录时间：2026-12-12（本记录为真实执行结果，非计划）

## 1. 测试环境

| 项目 | 实际环境 |
| --- | --- |
| 操作系统 | Windows 11（本机） |
| JDK | 本机 JDK 24 编译运行，`pom.xml` 的 `java.version` 仍为 17 |
| Maven | IDEA 自带 Maven（3.9.x），离线模式 `-o` |
| MySQL | 8.0.42，本机 `localhost:3306` |
| Node.js / npm | Node 24.14.0 / npm 11.9.0 |
| 前端 | Vite 8.4.2，开发服务器 5173 |
| 浏览器 | Microsoft Edge（自动化浏览器操作） |
| 库名 | `ai_student_job_agent` |

## 2. 自动化验证结果

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| 后端编译 | `mvn -o -q -DskipTests compile` | 退出码 0，无编译错误 |
| 前端类型检查 | `npm run typecheck`（vue-tsc --noEmit） | 退出码 0，无类型错误 |
| 后端启动 | `mvn spring-boot:run` | 启动成功，8080 监听正常 |
| 健康检查 | `GET /api/v1/health` | `code=200`，`status=UP` |

说明：第一阶段未新增单元测试类，接口正确性与异常分支由第 3 节 API 级联调覆盖；第二阶段已补充单元测试，见第 7 节。

## 3. API 级真实联调

联调按真实 HTTP 调用后端 8080：先 `POST /api/v1/auth/captcha`（SEQUENCE 类型）按提示解析图形顺序，再 `POST /api/v1/auth/login` 获取 `accessToken`，随后串联面试业务接口。

### 3.1 正常流程（7 个接口全部通过）

| 接口 | 校验内容 | 实际结果 |
| --- | --- | --- |
| `POST /interviews/sessions` | 创建技术岗会话，3 题 | `code=200`，`id=1`，状态 `IN_PROGRESS` |
| `GET /interviews/sessions/{id}` | 会话详情 | `code=200`，场景 `TECH`，状态正常 |
| `GET /interviews/sessions/{id}/questions` | 题目列表 | `code=200`，返回 3 题，`answered=false` |
| `POST /interviews/sessions/{id}/answers` | 逐题提交回答 | `code=200`，3 条回答入库，`answerId=1/2/3` |
| `POST /interviews/sessions/{id}/evaluate` | 逐条评分 | `code=200`，总分 63.10 / 66.60 / 59.50，`sourceType=RULE` |
| `GET /interviews/sessions/{id}/report` | 训练报告 | `code=200`，状态 `FINISHED`，综合 63.07（逻辑 59.67 / 完整 50.67 / 表达 80.00），含 3 题评价与改进建议 |
| `GET /interviews/sessions/page` | 历史分页 | `code=200`，`total=1`，记录含 `totalScore` |

AI 通道已真实验证：在 `application-local.yml`（`profile=local`）配置 DeepSeek Key 后，评分返回 `sourceType=AI`、`modelName=deepseek-chat`，单次耗时约 1.3 秒，三维分 30/20/40、综合 30.00，评价与改进建议均由模型生成（该题问自我介绍与岗位匹配，回答偏题，模型正确指出问题）。未配置 Key 或调用失败时自动降级为规则评分（`sourceType=RULE`）：实测无效 Key 返回 `401`、余额不足返回 `402`，均正常降级且接口仍返回 `code=200`。

### 3.2 异常与边界（真实返回）

| 用例 | 请求 | 实际结果 |
| --- | --- | --- |
| 未登录访问 | 无 Token 请求会话详情 | `HTTP 401` |
| 非法场景 | `sceneType=INVALID` | `HTTP 400`，`面试场景不合法，可选值：TECH、MANAGEMENT、COMPREHENSIVE` |
| 题量超限 | `questionCount=20` | `HTTP 400`，`面试题量不能超过 10 题` |
| 会话不存在 | `GET /sessions/999999` | `HTTP 404`，`面试训练不存在` |
| 回答不存在 | `evaluate` 传 `answerId=999999` | `HTTP 404`，`回答不存在` |
| 已结束会话继续作答 | 对 `FINISHED` 会话提交回答 | `HTTP 409`，`当前训练已结束，不能继续作答` |
| 跨会话题目作答 | 会话 2 提交会话 1 的题目 | `HTTP 404`，`面试问题不存在` |
| 空回答内容 | `answerContent=''` | `HTTP 400`，`回答内容不能为空` |

## 4. 数据库脚本执行记录

| 脚本 | 执行方式 | 结果 |
| --- | --- | --- |
| `01-create-database.sql` ~ `05-*.sql` | 本机 MySQL 命令行按序执行 | 全部 OK |
| `deploy/sql/13-interview.sql` | 同上 | 4 张表落库：`interview_session` / `interview_question` / `interview_answer` / `interview_evaluation` |
| `deploy/sql/14-interview-permissions.sql` | 同上 | STUDENT 角色获得 12 项面试权限（1 菜单 + 4 页面 + 7 接口） |

联调账号 `student01` 由本地 SQL 写入：STUDENT 角色、邮箱已验证、绑定演示班级。学生登录要求 `sys_user.email_verified_at` 非空，否则返回 `EMAIL_NOT_VERIFIED`。

## 5. 界面验证（真实数据）

后端 8080 + 前端 5173 同时运行，以真实账号登录后走查：

| 页面 | 验证内容 | 结果 |
| --- | --- | --- |
| 登录页 | 切换图片顺序验证码，按提示顺序点击 | 登录成功进入项目概览 |
| `/interview/history` | 历史列表 | 显示「技术岗 / 后端开发工程师 / 63.07 / 已完成」，无报错 |
| `/interview/report/1` | 报告页 | 综合 63.07、三维分数、3 题评价与建议、来源「规则」均正确 |
| `/interview/create` | 新建训练（综合素质 / 产品经理 / 3 题） | 成功跳转 `/interview/room/2`，第 1 题与作答框正常 |
| 侧边栏菜单 | 面试入口 | 修复后显示「新建面试训练」「面试历史记录」并可跳转 |

### 5.1 界面走查发现并修复的问题

| 问题 | 修复 |
| --- | --- |
| 侧边栏只有「项目概览」，看不到面试入口（页面需手输 URL） | 前端 PR 只注册了 `interviewRoutes`，未把菜单加入 `AppLayout.vue` 的 `menuCandidates`；补充两项菜单并按 `page.interview.create` / `page.interview.history` 权限过滤。属公共布局文件，已在 PR 中向组长说明 |

## 6. 测试结论

- 7 个业务接口全部 `code=200`，全链路「创建 → 出题 → 作答 → 评分 → 报告 → 历史」打通。
- 异常覆盖 401（未登录）、400（参数/枚举校验）、404（资源不存在/跨会话）、409（会话已结束），与统一响应体一致。
- 前端类型检查通过，4 个页面均以真实数据验证。
- 已知限制：
  - 第一阶段未配置 AI Key，真实大模型调用未测试，当前只验证了 RULE 降级链路（第二阶段已补测 AI 通道）；
  - 第一阶段无单元测试类（第二阶段已补充）；
  - 越权访问仅验证了「未登录」，未用第二个学生账号验证「访问他人会话」。

## 7. 第二阶段集成修复测试（2026-12-17）

本节对应组长第二阶段分工：创建面试时可选 `jobId`、岗位可见性校验、岗位名称快照、保留自主面试训练。

### 7.1 环境补充（仅本机测试库）

| 操作 | 原因 | 范围 |
| --- | --- | --- |
| 执行 `deploy/sql/08-job-matching.sql` | 测试库缺少 `job_post` 等岗位表，无法验证 `jobId` | 只建岗位模块自己的表 |
| 执行 `deploy/sql/09-job-matching-permissions.sql` | 学生缺少 `api.job.page`，岗位查询返回 403 | 只新增岗位权限与角色关系 |
| 执行 `deploy/sql/22-interview-job.sql` | 为 `interview_session` 增加 `job_id` 与索引（方案已由组长确认） | 只改面试表 |
| `UPDATE sys_user SET email_verified_at=NOW() WHERE username='student_demo'` | 演示学生邮箱未验证无法登录 | 只改演示数据 |
| 插入 2 条测试岗位 | 1 条 `PUBLISHED`（id=4）、1 条 `DRAFT`（id=5）用于可见性对比 | 测试后已删除 |
| 执行 `deploy/sql/17-demo-accounts.sql` | 创建四类角色演示账号 | 未改表结构 |

### 7.2 自动化测试

| 测试 | 命令 | 结果 |
| --- | --- | --- |
| 面试模块单元测试 | `mvn -o test -Dtest=InterviewServiceImplTest` | 17 项全部通过 |
| 岗位只读契约测试 | `mvn -o test -Dtest=JobReferenceQueryServiceTest` | 6 项全部通过 |
| 后端全量回归 | `mvn -o test` | 191 项全部通过，0 失败 0 错误 |
| 前端类型检查 | `npx vue-tsc --noEmit` | 退出码 0 |
| 前端构建 | `npm run build` | 构建成功 |
| 后端启动 | `mvn spring-boot:run`（`profile=local`） | 8080 监听，`GET /api/v1/health` 返回 `UP` |

单元测试覆盖的集成点：不传 `jobId` 创建自主训练、空白岗位名、岗位名去空格、非法场景 400、题目为空、他人场次 403、场次不存在 404、已结束 409、跨会话题目 404、重复作答覆盖并清旧评分、重复评分幂等、并发唯一键冲突返回已有评分、给他人回答评分 404、报告平均分与建议去重、分页参数收敛、关联岗位名称快照、伪造岗位名被忽略、岗位不可见时不落库。

### 7.3 接口级真实联调（11/11 通过）

登录方式：`POST /api/v1/auth/captcha`（`type=MATH`）按返回的算术表达式计算答案，再 `POST /api/v1/auth/login` 获取 `accessToken`。

| 用例 | 请求要点 | 预期 | 实际结果 |
| --- | --- | --- | --- |
| T0 学生查询可见岗位 | `GET /jobs/page?page=1&size=20` | 200 且含已发布岗 | 200，命中测试岗位 id=4 |
| T1 关联岗位 + 快照防伪造 | `jobId=4`，同时传 `position=FakePosition` | 200，`position` 取服务端岗位名 | 通过，`position == jobName`，伪造值被忽略 |
| T2 不传 `jobId` 自主训练 | `position=SelfTraining-DataAnalyst` | 200，`jobId`/`jobName` 为空 | 通过，`position` 保留手填值 |
| T3 无岗位无手填名称 | 只传场景与题量 | 200，`jobId`/`position` 为空 | 通过 |
| T4 草稿岗位不可见 | `jobId=5`（`DRAFT`） | 404 | 404「岗位不存在或已下架」 |
| T5 岗位不存在 | `jobId=999999` | 404 | 404「岗位不存在或已删除」 |
| T6 `jobId` 非法 | `jobId=-1` | 400 | 400「岗位 ID 必须为正数」 |
| T7 场景非法 | `sceneType=UNKNOWN` | 400 | 400「面试场景不合法，可选值：TECH、MANAGEMENT、COMPREHENSIVE」 |
| T8 关联场次详情 | `GET /sessions/{id}` | 200 且含 `jobId/jobName` | 通过，`jobId=4`，`position == jobName` |
| T9 历史列表快照 | `GET /sessions/page` | 200 且保留岗位快照 | 通过，列表项 `position` 为岗位名 |
| T10 关联场次完整流程 | 出题 → 3 次作答 → 评分 → 报告 | 全链路成功 | 通过，`sourceType=AI`、`model=deepseek-chat` |

### 7.4 落库核对（JDBC 直查）

```text
sess id=15 user=2 job_id=4    scene=TECH position=<服务端岗位名称快照> status=IN_PROGRESS q=3
sess id=16 user=2 job_id=null scene=TECH position=SelfTraining-DataAnalyst
sess id=17 user=2 job_id=null scene=COMPREHENSIVE position=null
evaluation: session=15 count=1 source=AI model=deepseek-chat
```

结论：关联岗位时 `job_id` 与 `position` 快照同时落库；自主训练时两者为空或仅保留手填岗位名。

### 7.5 测试数据清理

联调产生的 9 个场次、27 道题、9 条回答、3 条评分和 2 条测试岗位已全部删除，测试库只保留表结构与权限增量。

### 7.6 第二阶段的已知限制

- 历史列表 `SessionListItemView` 只返回 `position` 快照，不返回 `jobId/jobName`（详情与创建响应已返回），避免为列表额外增加可推导字段；如后续需要跳转岗位详情，再按组长确认补充。
- 岗位可见性按成员 3 提供的 `requireVisibleJob` 统一判定，未在本模块重复实现岗位状态规则。
- 未使用第二个学生账号做「访问他人场次」的真实 HTTP 越权验证，该分支由单元测试覆盖（403）。

## 8. 第三阶段：实时通信与消息队列（成员五）

### 8.1 自动化回归

| 项目 | 命令/方式 | 结果 |
| --- | --- | --- |
| 后端全量测试 | `mvn -q test` | 50 个测试套件，242 个测试通过，0 failure、0 error、0 skipped |
| 前端构建 | `npm run build` | `vue-tsc` 类型检查与 Vite 生产构建通过 |
| Compose 静态配置 | 用临时非敏感占位值填充必填变量后执行 `docker compose --env-file .env.example config --quiet` | 通过；仅验证配置展开，不代表容器部署验收 |

通知模块新增 20 个测试，覆盖事务内通知与 Outbox 原子写入、Broker ACK 后状态推进、失败退避与最终失败时停止本批、租约竞争、消费幂等、手动 ACK、离线补发、PING/PONG、客户端 ACK、真实 WebSocket Upgrade 和真实 Kafka Broker 保序/广播。另有 3 个 WebSocket 票据测试，验证普通访问令牌与短期 WS 票据不能混用。

### 8.2 真实协议与真实中间件证据

- `NotificationWebSocketIntegrationTest` 使用随机端口 Tomcat 与 JDK `HttpClient` WebSocket 客户端完成真实 HTTP Upgrade，验证 CONNECTED、PING/PONG、ACK/ACK_OK；普通长期 access token 握手被 HTTP 401 拒绝，不是用 HTTP 200 冒充 WebSocket 成功。
- `NotificationKafkaIntegrationTest` 使用 KRaft 模式 `@EmbeddedKafka`（3 个分区）、真实生产者和消费者。同一 `recipientId` 的两条事件进入 partition 0，offset 依次为 0、1；两个独立消费组均收到两条事件，验证分区键保序和多实例广播基础。
- `NotificationOutboxDispatcherTest` 验证发送异常重试及达到最大次数转 FAILED 时均停止当前批次，防止同用户后序消息越过前序消息。
- 实习审批通过与 AI 面试完成通过既有业务测试验证通知调用；退回、驳回和办结已在对应事务路径接入同一通知服务，待部署环境做端到端验收。

### 8.3 本机验证边界

- 本机 Docker Desktop Linux Engine 未运行，`docker info` 返回命名管道不存在，因此未宣称 Docker Compose 容器启动、25 号 SQL 实际迁移、浏览器 WebSocket 代理、多进程业务联调或 Kafka 故障演练通过。
- 上述真实协议测试是独立自动化测试证据；Docker/MySQL/Nginx/浏览器端到端验收仍由组长部署环境执行。
- 未提交真实密码、JWT 密钥、SMTP 授权码或本地 `.env`；演示环境敏感值由未提交的 `.env` 注入。
