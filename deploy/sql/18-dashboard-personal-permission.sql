-- 个人数据统计接口权限增量脚本（成员6，第二阶段）。
-- 执行前提：已执行 01 至 17 号 SQL。
-- 本脚本只新增一条 API 权限及角色授权关系：
--   api.dashboard.personal   学生/辅导员/院系管理员可访问个人数据统计
-- 不修改表结构、不修改已有权限编码、不创建或删除用户。
-- 说明：数据范围仍由后端 DataScopeService 在运行时强制校验，
--       接口权限不能替代数据范围判断。

USE ai_student_job_agent;

START TRANSACTION;

INSERT INTO sys_permission (
    permission_code,
    permission_name,
    permission_type,
    resource_path,
    http_method,
    parent_id,
    sort_no,
    status,
    deleted
)
VALUES
    ('api.dashboard.personal', '个人数据统计', 'API',
        '/api/v1/dashboard/personal', 'GET', NULL, 450, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    deleted = VALUES(deleted);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.dashboard.employment'
SET child.parent_id = parent.id
WHERE child.permission_code = 'api.dashboard.personal';

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'api.dashboard.personal'
    )
WHERE role_row.role_code IN ('STUDENT', 'COUNSELOR', 'COLLEGE_ADMIN')
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

COMMIT;
