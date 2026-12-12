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

说明：本模块当前**未新增单元测试类**，接口正确性与异常分支由第 3 节 API 级联调覆盖。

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
  - 未配置 AI Key，真实大模型调用未测试，当前只验证了 RULE 降级链路；
  - 本模块暂无单元测试类；
  - 越权访问仅验证了「未登录」，未用第二个学生账号验证「访问他人会话」。
