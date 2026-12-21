USE ai_student_job_agent;

-- =============================================================
-- 31 登录日志（成员2：文件安全与日志）
-- 说明：
--   1. 登录成功 / 失败（含失败原因、IP、UA）由 auth 模块写入 auth_login_log，
--      已有逻辑不动，本脚本只补"怎么查"的权限；
--   2. 前端把"登录日志"做成操作日志页面的第二个 tab，不新增菜单，
--      所以这里只新增一个 API 权限；
--   3. 接口权限 api.audit.login-log.page 四个角色都授，
--      数据范围仍由后端按角色强制收敛（管理员 / 辅导员 = 全部，HR / 学生 = 只本人）；
--   4. 可重复执行：权限行按 permission_code 幂等，授权行按 (role_id, permission_id) 幂等；
--      27 号脚本没执行时 parent 为 NULL，权限行照样能建出来。
-- =============================================================

INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, http_method, parent_id, sort_no, status)
VALUES ('api.audit.login-log.page', '查询登录日志', 'API',
        '/api/v1/audit/login-logs', 'GET',
        (SELECT id FROM (
            SELECT id FROM sys_permission WHERE permission_code = 'page.system.operation-log'
        ) AS parent_permission),
        602, 1)
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        http_method     = 'GET',
                        parent_id       = VALUES(parent_id),
                        sort_no         = VALUES(sort_no),
                        status          = 1;

-- 四个角色都能查（数据范围由后端按角色收敛）
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code = 'api.audit.login-log.page'
LEFT JOIN sys_role_permission rp
  ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.role_code IN ('COLLEGE_ADMIN', 'COUNSELOR', 'HR', 'STUDENT')
  AND rp.id IS NULL;

-- 校验结果：权限行
SELECT permission_code, permission_name, permission_type, resource_path, http_method, parent_id, sort_no
FROM sys_permission
WHERE permission_code = 'api.audit.login-log.page';

-- 校验结果：各角色授权
SELECT r.role_code, p.permission_code
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.permission_code = 'api.audit.login-log.page'
ORDER BY r.role_code;
