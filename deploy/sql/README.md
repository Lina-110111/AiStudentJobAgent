# 数据库脚本使用说明

## 执行顺序

1. `01-create-database.sql`
2. `02-create-tables.sql`
3. `03-init-basic-data.sql`
4. `04-auth-rbac.sql`
5. `05-user-management-permissions.sql`
6. `06-policy-dashboard.sql`
7. `07-policy-dashboard-permissions.sql`
8. `08-job-matching.sql`
9. `09-job-matching-permissions.sql`

## DBeaver 执行步骤

1. 使用 MySQL 8 连接本机数据库。
2. 按上述顺序打开并执行 SQL 文件。
3. 使用“执行脚本”而不是只执行单条语句。
4. 执行 01–03 后刷新数据库，确认基础表、四个固定角色和明确标注的演示组织数据存在。
5. 执行 `04-auth-rbac.sql` 前，先检查 `sys_user.email` 是否存在重复的非空值（包括空字符串）。
6. 执行 04–05 后，确认用户、认证和权限种子数据已写入。
7. 执行 06–07 后，确认政策问答、就业数据相关表及权限已创建。
8. 执行 `08-job-matching.sql` 后，确认 `job_post`、`job_application`、`job_match_record` 三张表存在。
9. 执行 `09-job-matching-permissions.sql` 后，确认 `menu.job`、`page.job.*`、`button.job.*`、`api.job.*` 权限及角色授权已写入。

`03-init-basic-data.sql` 中的“演示院系”“演示班级”“演示企业”和 `08-job-matching.sql` 中的演示岗位均为明确标注的占位数据，不代表真实组织或招聘信息。本阶段没有初始化任何公开默认用户密码。

脚本不会删除现有业务数据。若目标数据库中已有同名表，需要先人工核对结构。

`04-auth-rbac.sql` 通过元数据检查避免重复新增 `sys_user` 字段和邮箱唯一索引；权限与角色权限初始化使用唯一键和 `ON DUPLICATE KEY UPDATE`，可以重复执行。

`08-job-matching.sql` 只新增岗位业务表，`job_application` 记录投递时使用的简历 `resume_id` 与版本 `resume_version_id`，`job_match_record` 记录匹配使用的 `resume_version_id`（老库用 `21-cross-module-relations.sql` 增量补齐）；`09-job-matching-permissions.sql` 只维护岗位模块权限及其角色关系，不修改已有模块权限编码。执行权限脚本后，用户应重新登录或刷新权限缓存。

## 智能简历模块脚本（成员2）

1. `15-resume.sql`：新增 `resume`、`resume_version`、`resume_parse_record`、`resume_diagnosis` 四张表，不改动任何基础表字段。
2. `16-resume-permissions.sql`：新增简历模块 22 条权限（菜单 1、页面 3、按钮 6、接口 12）及角色映射；学生全量可写，辅导员与院系管理员只读。

执行完 16 号脚本后，让学生账号重新登录以刷新权限。本模块未提供 `17-resume-demo.sql`，因为简历演示数据依赖真实落盘文件，演示统一走“上传真实文件”流程，详见 `docs/运行说明-智能简历.md`。

## 政策与就业数据看板模块脚本（成员6，第二阶段）

1. `18-dashboard-personal-permission.sql`：新增 `api.dashboard.personal` 一条 API 权限并授权给 `STUDENT`、`COUNSELOR`、`COLLEGE_ADMIN`；数据范围仍由后端 `DataScopeService` 运行时校验。
2. `19-demo-scope-data.sql`：在 `17-demo-accounts.sql` 基础上补充演示账号的邮箱验证状态、学生档案、辅导员带班、HR 企业归属和院系管理员院系范围，用于个人数据统计的数据范围联调。只写演示数据，可重复执行。

`GET /api/v1/dashboard/personal` 只返回当前账号数据范围内的真实数据，不回退全校演示数据；其他角色调用返回 403。

## 实习管理模块第二阶段脚本（成员4）

1. `20-internship-company-job.sql`：为 `internship_application` 增加可空的 `company_id`、`job_id` 逻辑关联字段，以及 `(company_id, status)`、`job_id` 两个索引；历史数据通过 `company_name`、`position_name` 快照保留，脚本可重复执行。字段与索引变更待组长确认后，再在共享库统一执行。
2. 演示账号与数据范围沿用 `17-demo-accounts.sql`、`19-demo-scope-data.sql`。本地演示用的企业扩充、旧账号到 demo 账号的一次性数据映射、辅导员带班去重等整理脚本不纳入正式迁移，由组长统一评估。
3. 实习申请的企业、岗位由服务端校验并生成名称快照；导师、辅导员由服务端推导，不再接受学生传入的 `mentorId`、`counselorId`。

## 岗位申请关联简历版本脚本（成员3，简历模块联调）

1. `21-cross-module-relations.sql`：为岗位模块自己的 `job_application` 增加投递版本 `resume_version_id`，为 `job_match_record` 增加匹配版本 `resume_version_id`，两列均可空、脚本可重复执行（列已存在时跳过）；不修改 `resume`、`resume_version` 等他人模块的表。
2. 同步更新 `08-job-matching.sql` 的建表语句，全新环境直接包含两个版本字段。
3. 版本 ID 来自简历契约 `resolveForCurrentStudent` 返回的 `versionId`，岗位模块只调用该契约，不直接查简历表；历史数据两列保持 NULL，不做回填。

## 管理员开通、动态菜单与运行时字典（成员1）

1. `23-rbac-admin-menu-dictionary.sql`：新增 `sys_user_invitation`、`sys_dict_type`、`sys_dict_item` 三张表，以及邀请、字典管理和字典读取权限。
2. 同一脚本初始化 `user_status`、`role_code`、`job_status`、`application_status`、`internship_status`、`resume_status`、`interview_scene`、`permission_type` 八组运行时字典。
3. 邀请令牌只存 HMAC-SHA256 摘要；脚本不创建邀请记录，也不包含密码。执行后管理员重新登录以加载新菜单和字典权限。

## 全文检索模块脚本（成员3）

1. `24-search-permissions.sql`：新增全文检索模块权限——菜单 `menu.search`（`/search`，排序 35）、页面 `page.search`，以及接口 `api.search.jobs`、`api.search.policies`、`api.search.index.status`、`api.search.index.rebuild`；学生、辅导员、HR、院系管理员拥有菜单/页面/检索/状态只读权限，`api.search.index.rebuild` 仅授予院系管理员。脚本通过子查询解析角色与父菜单 ID（不硬编码 ID），并使用唯一键 + `ON DUPLICATE KEY UPDATE` 保证可重复执行。
2. 该脚本为核心自动执行脚本，已加入 `docker-compose.yml` 的 MySQL 初始化挂载列表。执行后相关用户重新登录以加载“全文检索”菜单。

## 实时通信与消息队列脚本（成员5）

1. `25-realtime-notification.sql`：新增 `notification_message`、`notification_outbox`、`notification_consume_log` 三张表，以及 `menu.notification`、`page.notification.center`、`api.notification.use`、`api.notification.ops` 权限；通知使用 Kafka + WebSocket，消费幂等由 `notification_consume_log` 保证。
2. 权限段已对齐当前 `sys_permission` 表结构（见下文“集成修正说明”），并加入 `docker-compose.yml` 首次初始化列表；该兼容修改已随成员6 第三阶段 PR 提交，仍请模块负责人复核后续权限种子演进。

## 实时分析与推荐模块脚本（成员6，第三阶段）

1. `27-behavior-recommend.sql`：新增 `user_behavior_event`（行为事件，`(user_id,event_id)` 唯一键幂等）、`user_interest_feature`（实时兴趣特征）、`job_recommendation`（推荐批次快照与理由）、`behavior_consume_log`（Kafka/本地降级特征计算幂等表，以 `event_id` 为主键）四张表；不修改任何已有表结构。
2. `28-behavior-permissions.sql`：按当前 `sys_permission` 真实列结构（`permission_code/permission_name/permission_type/resource_path/http_method/parent_id/sort_no/...`）新增 3 个页面权限（我的就业数据、实时数据大屏、智能岗位推荐）与 5 个 API 权限（含 `api.dashboard.wsTicket` 大屏 WebSocket 票据），并补授学生 `menu.dashboard` 菜单；学生/辅导员/院系管理员/HR 按职责授权，可重复执行。
3. `29-behavior-demo.sql`：写入明确标注 `is_demo=1` 的行为种子事件（约 490 条，覆盖近 24 小时与最近 30 分钟）与推荐曝光批次，并按与后端一致的权重重建演示账号的兴趣特征；用户 ID 按 `student_demo/counselor_demo/admin_demo` 用户名查询，不依赖固定自增值；重跑只删除 `is_demo=1` 与 `batch_no LIKE 'demo-rec-%'` 的种子行，不影响真实采集事件。

执行顺序：`27` → `28` →（需要演示数据时，先执行 `17`、`19`）`29`，执行后相关账号重新登录加载菜单。大屏接口 `GET /api/v1/dashboard/realtime/snapshot` 仅对辅导员、院系管理员开放，数据范围由 `DataScopeService` 强制；无数据时返回 0 与空数组，不回退全校演示数据。

## 演示企业与 HR 归属（实习演示数据）

1. `30-demo-companies.sql`：扩充课堂演示企业（互联网/金融/制造/教育等行业），并将演示 HR `hr_demo` 归属到全部演示企业；学生选择任一演示企业提交实习申请后，HR 待办均可按企业范围看到并审批。
2. 企业按 `company_code` 幂等插入，HR 归属按 `(company_id, user_id)` 唯一键幂等、按 code 关联而不依赖自增 ID；归属段依赖 17 已创建 `hr_demo`，账号未建时空跑不写入。执行后清理企业下拉缓存 `jobagent:job:companies`。

## Docker Compose 初始化顺序（方案 B：答辩演示优先）

`docker-compose.yml` 默认初始化表结构、基础数据、权限、四角色账号、数据范围、演示企业与 HR 归属及实习演示数据；`29` 大屏行为种子数据仅由可选 override 加载。容器内文件名按字典序执行，因此通过**挂载目标文件名**固定真实依赖顺序，而不是只看源文件编号。

| 顺序 | 容器内目标文件 | 源文件 | 实际依赖 |
|---:|---|---|---|
| 1 | `01-create-database.sql` | 01 | 创建数据库 |
| 2 | `02-create-tables.sql` | 02 | 全部核心表与 `sys_permission` 权威结构 |
| 3 | `03-init-basic-data.sql` | 03 | 院系/班级/演示企业等基础数据（演示范围脚本使用固定 ID 1） |
| 4 | `04-auth-rbac.sql` | 04 | 角色等 RBAC 基础数据 |
| 5 | `05-user-management-permissions.sql` | 05 | 用户与权限管理菜单/权限 |
| 6 | `05z-demo-accounts.sql` | **17** | 仅依赖 04 角色；必须早于 08 的岗位种子守卫 |
| 7–8 | `06`、`07` | 06、07 | 政策/看板业务结构与权限 |
| 9 | `08-job-matching.sql` | 08 | 依赖 03 的 `DEMO_COMPANY` 与至少一个 `sys_user`（17 已提前） |
| 10–12 | `09`、`10`、`11` | 09、10、11 | 岗位权限、实习表/审批流定义与实习权限 |
| 13–16 | `13`–`16` | 13–16 | AI 面试、简历表与各自权限 |
| 17 | `18-dashboard-personal-permission.sql` | 18 | 个人看板权限；已补 `USE` |
| 18 | `19-demo-scope-data.sql` | **19** | 依赖 17 账号、03 的院系/班级/企业 ID、学生档案表；已补 `USE` |
| 19–22 | `20`–`23` | 20–23 | 实习企业/岗位字段、跨模块关系（依赖 08/15 表）、面试岗位字段、RBAC/菜单/字典 |
| 23 | `24-search-permissions.sql` | 24 | 检索权限；已对齐 `sys_permission` 现有列结构 |
| 24 | `25-realtime-notification.sql` | 25 | 通知三表与权限；权限段已做同样列名对齐 |
| 25 | `26-file-upload.sql` | 26 | `file_record`，文件模块运行依赖 |
| 26–27 | `27`、`28` | 27、28 | 行为/特征/推荐/幂等表与大屏/推荐/采集权限 |
| 28 | `29-demo-companies.sql` | **30** | 扩充演示企业并将 `hr_demo` 归属到全部演示企业；依赖 17 账号、19 范围，排在 12 演示单之前 |
| 29（可选） | `29-behavior-demo.sql` | **29** | 依赖 17 账号、19 范围、08 岗位、27 表；仅 demo override |
| 30 | `30-internship-demo.sql` | **12** | 依赖 19 的学生档案/带班关系、10 的流程定义；放在 20–23 表结构变更后 |

启动方式：

```bash
# 默认：四角色账号 + 数据范围 + 实习演示数据（不含 29 行为种子）
docker compose up -d

# 追加：29 大屏行为演示数据
docker compose -f docker-compose.yml -f docker-compose.demo.yml up -d
```

注意：

- `17` 在 compose 中挂载为 `05z-demo-accounts.sql`；`30` 挂载为 `29-demo-companies.sql`；`12` 挂载为 `30-internship-demo.sql`；`19` 保持 `19-demo-scope-data.sql`，位于 17/18 之后、20 之前。源文件名不变，手工执行也应按上述依赖顺序。
- `29` 不进入默认初始化；`docker-compose.demo.yml` 现在只负责追加 `29`。
- MySQL 官方镜像只在**数据卷为空的首次初始化**执行 `/docker-entrypoint-initdb.d`；已有 `mysql_data` 卷不会重跑。演示机应使用新数据卷；若宿主机端口冲突，在根目录未提交的 `.env` 设置 `MYSQL_HOST_PORT=3308`（仓库默认仍为 3307）。
- Compose 读取根目录 `.env`（不会自动读取本地 `.env.local`）；至少需要设置 `MYSQL_PASSWORD`、`MYSQL_ROOT_PASSWORD`、`JWT_SECRET`、`APP_SECURITY_HMAC_SECRET`。compose 会把 `MYSQL_USER/MYSQL_PASSWORD` 映射为后端容器的 `DB_USERNAME/DB_PASSWORD`。
- 手工在全新空库执行时，也应在 `05` 后先执行 `17`，再继续 `06` 及后续脚本；或按原编号执行完 `17/19` 后**重跑一次幂等的 `08`** 补入岗位，再执行 `12`（必须在 19 后）与 `29`。

## 集成修正说明（24/25 权限脚本列名对齐）

`24-search-permissions.sql`（原提交人 wenya1234，`6abbbb7`）与 `25-realtime-notification.sql`（原提交人 mengyaowang193，`641e88b`）原先的权限插入使用 `code/name/type/path/sort_order/icon/method/description` 列名，与权威表结构 `02-create-tables.sql` 的 `permission_code/permission_name/permission_type/resource_path/http_method/parent_id/sort_no/status/deleted`（无 `icon/description` 列）不一致；修复前全新空库执行分别报：

```text
24: ERROR 1054 (42S22) at line 13: Unknown column 'code' in 'field list'
25: ERROR 1054 (42S22) at line 60: Unknown column 'code' in 'field list'
```

当前提交中的兼容修改仅把列名/取值映射到现有结构、补充 `status/deleted` 过滤，并将 `ON DUPLICATE KEY UPDATE id=id` 改为无歧义的 `role_id=role_id`；**未改变任何权限编码、资源路径、HTTP 方法与角色授权范围**。菜单图标由前端 `AppLayout.vue` 按 `permission_code` 映射。若两位模块负责人后续调整各自权限种子，请以本文件与 `02-create-tables.sql` 的结构为准，并避免重新引入旧列名。
