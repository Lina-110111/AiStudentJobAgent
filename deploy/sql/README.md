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
