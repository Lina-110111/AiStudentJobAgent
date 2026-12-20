USE ai_student_job_agent;

SET @db := DATABASE();

-- =============================================================
-- 27 操作日志中心（成员2）：日志查询页面的菜单 / 页面 / 接口权限
-- 说明：
--   1. 只新增 sys_permission 与 sys_role_permission 行，不改任何表结构；
--   2. 页面挂在"用户与权限"（menu.auth）菜单下，路径 /admin/operation-logs；
--   3. 默认只授给院系管理员（COLLEGE_ADMIN）；需要辅导员也能看时，
--      把下面第 3 步的 role_code 再加上 COUNSELOR 即可；
--   4. 可重复执行：权限行按 permission_code 幂等，授权行按 (role_id, permission_id) 幂等。
-- =============================================================

-- 1. 页面权限
INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, parent_id, sort_no, status)
SELECT 'page.system.operation-log', '操作日志', 'PAGE', '/admin/operation-logs', p.id, 60, 1
FROM sys_permission p
WHERE p.permission_code = 'menu.auth'
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        sort_no         = VALUES(sort_no),
                        status          = 1;

-- 2. 接口权限（父级是上面的页面权限）
INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, http_method, parent_id, sort_no, status)
SELECT 'api.audit.operation-log.page', '查询操作日志', 'API',
       '/api/v1/audit/operation-logs', 'GET', p.id, 601, 1
FROM sys_permission p
WHERE p.permission_code = 'page.system.operation-log'
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        http_method     = 'GET',
                        status          = 1;

-- 3. 授予院系管理员（日志属于管理侧能力，默认不授学生/企业）
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code IN ('page.system.operation-log', 'api.audit.operation-log.page')
LEFT JOIN sys_role_permission rp
  ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.role_code = 'COLLEGE_ADMIN'
  AND rp.id IS NULL;

-- 校验结果
SELECT p.permission_code, p.permission_name, p.permission_type, p.resource_path, p.parent_id, p.sort_no
FROM sys_permission p
WHERE p.permission_code IN ('page.system.operation-log', 'api.audit.operation-log.page');

SELECT r.role_code, p.permission_code
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.permission_code IN ('page.system.operation-log', 'api.audit.operation-log.page')
ORDER BY r.role_code, p.permission_code;
