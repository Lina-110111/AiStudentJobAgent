USE ai_student_job_agent;

-- 用户管理后端权限增量脚本。
-- 执行前提：已执行 01、02、03、04 SQL。
-- 本脚本只新增权限和角色权限关系，不修改已有编码，不创建或删除用户。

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
    ('button.user.update', '编辑用户资料', 'BUTTON', NULL, NULL, NULL, 60, 1, 0),
    ('button.user.reset-password', '重置用户密码', 'BUTTON', NULL, NULL, NULL, 70, 1, 0),
    ('button.user.logs', '查看用户安全记录', 'BUTTON', NULL, NULL, NULL, 80, 1, 0),

    ('api.user.update', '编辑用户资料', 'API',
        '/api/v1/users/{id}', 'PUT', NULL, 150, 1, 0),
    ('api.user.password-reset', '重置用户密码', 'API',
        '/api/v1/users/{id}/password-reset', 'POST', NULL, 160, 1, 0),
    ('api.user.login-log.page', '查询用户登录记录', 'API',
        '/api/v1/users/{id}/login-logs', 'GET', NULL, 170, 1, 0),
    ('api.user.operation-log.page', '查询用户操作记录', 'API',
        '/api/v1/users/{id}/operation-logs', 'GET', NULL, 180, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.user.management'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.user.update',
    'button.user.reset-password',
    'button.user.logs',
    'api.user.update',
    'api.user.password-reset',
    'api.user.login-log.page',
    'api.user.operation-log.page'
);

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'button.user.update',
        'button.user.reset-password',
        'button.user.logs',
        'api.user.update',
        'api.user.password-reset',
        'api.user.login-log.page',
        'api.user.operation-log.page'
    )
WHERE role_row.role_code = 'COLLEGE_ADMIN'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

COMMIT;
