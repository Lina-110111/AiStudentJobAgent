# 数据库脚本使用说明

## 执行顺序

1. `01-create-database.sql`
2. `02-create-tables.sql`
3. `03-init-basic-data.sql`
4. `04-auth-rbac.sql`
5. `05-user-management-permissions.sql`

## DBeaver 执行步骤

1. 使用 MySQL 8 连接本机数据库。
2. 依次打开三个 SQL 文件。
3. 使用“执行脚本”而不是只执行单条语句。
4. 执行完成后刷新数据库，确认 11 张基础表存在。
5. 检查 `sys_role` 中存在四个固定角色。
6. 执行 `04-auth-rbac.sql` 前，先检查 `sys_user.email` 是否存在重复的非空值（包括空字符串）。
7. 执行 `04-auth-rbac.sql` 后，确认新增 7 张用户与认证相关表及权限种子数据。
8. 执行 `05-user-management-permissions.sql` 后，确认用户编辑、密码重置和用户日志权限已写入。

`03-init-basic-data.sql` 中的“演示院系”“演示班级”“演示企业”均为明确标注的占位数据。本阶段没有初始化任何用户、密码或真实组织数据。

脚本不会删除或覆盖现有业务数据。若目标数据库中已有同名表，需要先人工核对结构。

`04-auth-rbac.sql` 通过元数据检查避免重复新增 `sys_user` 字段和邮箱唯一索引；
权限与角色权限初始化使用唯一键和 `ON DUPLICATE KEY UPDATE`，可以重复执行。
该脚本不会创建默认管理员，也不会写入任何公开默认密码。
