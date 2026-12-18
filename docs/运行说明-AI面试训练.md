# 运行说明 - AI 面试训练模块（成员5）

> 分支：`feature/ai-interview`　测试记录：`docs/测试记录-AI面试训练.md`

## 1. 依赖与前置

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17（本机用 24 也可编译运行） | 后端编译目标 17 |
| Maven | 3.9.x | 可用 IDEA 内置 Maven |
| Node.js | 20.19+ / 22.12+ | 前端 Vite 8.4.2 要求 |
| MySQL | 8.0 | 字符集 `utf8mb4`，库名 `ai_student_job_agent` |
| Kafka | 3.8.x（KRaft） | 第三阶段实时通知；本地默认 `localhost:9092` |
| DBeaver | 任意近期版本 | 执行 SQL 脚本（也可用 mysql 命令行） |

敏感配置通过环境变量注入，仓库内不保存明文：

```bash
DB_USERNAME=<数据库账号>
DB_PASSWORD=<数据库密码>
JWT_SECRET=<至少 32 字节随机串>
APP_SECURITY_HMAC_SECRET=<至少 32 字节随机串>
```

`APP_SECURITY_HMAC_SECRET` 缺失或不足 32 字节时后端启动失败。

## 2. 数据库初始化顺序

1. `deploy/sql/01-create-database.sql`
2. `deploy/sql/02-create-tables.sql` ~ `05-user-management-permissions.sql`
3. 本模块脚本：
   - `deploy/sql/13-interview.sql`：4 张表（场次、问题、回答、评分）
   - `deploy/sql/14-interview-permissions.sql`：面试菜单/页面/接口权限，授权 STUDENT
   - `deploy/sql/22-interview-job.sql`：可选岗位关联
   - `deploy/sql/25-realtime-notification.sql`：第三阶段通知、Outbox、消费去重与通知权限

两个脚本均可重复执行（建表 `IF NOT EXISTS`，种子用唯一键或存在性判断）。

命令行执行示例（Windows PowerShell）：

```powershell
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Get-Content -Raw -Encoding UTF8 deploy\sql\13-interview.sql |
  & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p --default-character-set=utf8mb4
```

## 3. 启动

```bash
# 后端（8080，接口前缀 /api/v1）
cd backend
mvn spring-boot:run
# 或先打包：mvn -DskipTests package && java -jar target/ai-student-job-agent.jar

# 前端（5173，/api 代理到 8080）
cd frontend
npm install
npm run dev
```

启动后访问 `http://localhost:8080/api/v1/health`，返回 `code=200`、`status=UP` 即后端正常。CORS 已允许 `http://localhost:5173`。

## 4. 权限与演示账号准备

注册页只能注册学生，且学生登录要求邮箱已验证；本地邮件通道为禁用实现，需要手工准备账号。本机联调账号由 SQL 直接写入：

| 账号 | 角色 | 关联数据 |
| --- | --- | --- |
| `student01` | STUDENT | `student_profile`：学号 2024110135，演示班级，本科，2026 届；`email_verified_at` 必须非空 |

演示密码仅用于本地联调，请通过本机安全渠道获取，不要写入仓库或用于正式环境。正式环境可由管理员在「用户管理」创建账号并分配 STUDENT 角色。

## 5. 页面入口

| 路由 | 页面 | 权限编码 |
| --- | --- | --- |
| `/interview/create` | 新建面试训练 | `page.interview.create` |
| `/interview/room/:id` | 面试作答 | `page.interview.room` |
| `/interview/report/:id` | 面试训练报告 | `page.interview.report` |
| `/interview/history` | 面试历史记录 | `page.interview.history` |

路由由 `frontend/src/router/interviewRoutes.ts` 提供，已在 `router/index.ts` 注册；菜单项在 `AppLayout.vue` 的 `menuCandidates` 中按权限自动显示（本次补充，属公共布局文件，已向组长说明）。

## 6. 接口清单

| 方法 | 路径 | 权限编码 |
| --- | --- | --- |
| POST | `/api/v1/interviews/sessions` | `api.interview.create` |
| GET | `/api/v1/interviews/sessions/page` | `api.interview.page` |
| GET | `/api/v1/interviews/sessions/{id}` | `api.interview.detail` |
| GET | `/api/v1/interviews/sessions/{id}/questions` | `api.interview.questions` |
| POST | `/api/v1/interviews/sessions/{id}/answers` | `api.interview.answer` |
| POST | `/api/v1/interviews/sessions/{id}/evaluate` | `api.interview.evaluate` |
| GET | `/api/v1/interviews/sessions/{id}/report` | `api.interview.report` |

创建会话请求体：`{"sceneType":"TECH","position":"后端开发工程师","questionCount":3}`，`sceneType` 取值 `TECH` / `MANAGEMENT` / `COMPREHENSIVE`，题量 3–10。

## 7. AI 评分配置（可选）

未配置 Key 时评分自动降级为规则评分（`sourceType=RULE`），功能可完整演示。

本模块与政策问答模块共用同一套模型环境变量，配一次即可两处生效：

```bash
AI_BASE_URL=https://api.deepseek.com
AI_API_KEY=<你的 Key>
AI_MODEL=deepseek-chat
```

- 只配置 `AI_API_KEY` 即视为启用，默认地址 `https://api.deepseek.com`、默认模型 `deepseek-chat`、默认超时 20 秒。
- 也可用 `APP_AI_*`（`APP_AI_ENABLED` / `APP_AI_BASE_URL` / `APP_AI_API_KEY` / `APP_AI_MODEL` / `APP_AI_TIMEOUT_MS`）单独覆盖，优先级高于 `AI_*`。

Key 只放本机环境变量，不提交仓库。

## 8. 一条完整演示链路（已实测通过）

| 步骤 | 操作 | 预期 |
| --- | --- | --- |
| 1 | 打开 `http://localhost:5173/login`，切换图片顺序验证码并登录 `student01` | 进入项目概览，侧边栏出现面试菜单 |
| 2 | 新建面试训练：综合素质 / 产品经理 / 3 题 | 跳转答题页，显示第 1 题 |
| 3 | 逐题填写回答并提交 | 题目状态变为已回答 |
| 4 | 对每条回答触发评分 | 返回逻辑性/完整性/表达力/综合分，来源显示 AI 或规则 |
| 5 | 查看训练报告 | 综合分、三维均分、逐题评价与改进建议，状态「已完成」 |
| 6 | 打开面试历史记录 | 列表显示场景、岗位、得分、状态与时间 |

异常演示：未登录访问 → 401；题量填 20 → 400；访问不存在的会话 → 404；对已结束会话继续作答 → 409。

## 9. 第三阶段：实时通信与消息队列

启动前增加 Kafka 配置（本地默认值已可用于 `localhost:9092`）：

```bash
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
KAFKA_NOTIFICATION_TOPIC=jobagent.notification
INSTANCE_ID=local
```

Docker Compose 已加入 Kafka KRaft 单节点，宿主机与容器外部监听端口均为 `9092`；容器内后端通过 `kafka:29092` 访问。执行 `docker compose up -d kafka` 可先启动 Kafka。前端、后端、ES、MySQL、Kafka 的宿主机端口依次为 `8088`、`8080`、`9200`、`3307`、`9092`。Nginx 与 Vite 均已代理 `/ws/notifications` 的真实 WebSocket Upgrade。

本地启动多个后端实例时，必须分别设置不同且稳定的 `INSTANCE_ID`（如 `local-a`、`local-b`），才能形成独立消费组并验证多实例广播。执行 25 号 SQL 后重新登录，以刷新菜单和权限。

通知中心入口为 `/notifications`，权限为 `page.notification.center`。面试最后一题评分完成或实习审批状态变化时，业务事务同时写入通知和 Outbox；后台收到 Kafka `acks=all` 确认后才将 Outbox 标为 `SENT`。每个后端实例使用独立消费组实现多实例广播，消费去重表避免重复推送。

浏览器每 15 秒发送应用层 `PING`，服务端返回 `PONG`；断线后按 1、2、4…30 秒指数退避重连。WebSocket 地址只携带 60 秒有效的专用票据，长期 accessToken 不能用于握手。通知以用户 ID 为 Kafka key，消费者手动确认；浏览器收到通知后发送 `ACK`，未 ACK 的通知在重连时补发。

院系管理员可在通知中心查看 Outbox 待投递、发送中、失败数量和最早积压时间，并将失败消息重新入队。生产者超过重试上限后标记 `FAILED`，消费者异常经过指数退避后进入 `jobagent.notification.DLT`。
