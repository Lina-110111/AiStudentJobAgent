USE ai_student_job_agent;

SET @db := DATABASE();

-- =============================================================
-- 27 操作日志中心（成员2）：日志查询的菜单 / 页面 / 接口权限
-- 说明：
--   1. 只新增 sys_permission 与 sys_role_permission 行，不改任何表结构；
--   2. 两个入口共用一套接口：
--      · page.system.operation-log  /admin/operation-logs  全量视图
--        → 院系管理员（COLLEGE_ADMIN）、辅导员（COUNSELOR）
--      · page.my.operation-log      /my/operation-logs     仅本人视图
--        → 企业 HR（HR）、学生（STUDENT）
--   3. 接口权限 api.audit.operation-log.page 四个角色都授；
--      但数据范围由后端按角色强制收敛（管理员/辅导员=全部，HR/学生=只本人），
--      前端传的 operatorUserId 对学生和 HR 一律忽略，改不了"看别人"；
--   4. 可重复执行：权限行按 permission_code 幂等，授权行按 (role_id, permission_id) 幂等。
-- =============================================================

-- 1. 页面权限：全量视图（用户与权限 → 操作日志）
INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, parent_id, sort_no, status)
SELECT 'page.system.operation-log', '操作日志', 'PAGE', '/admin/operation-logs', p.id, 60, 1
FROM sys_permission p
WHERE p.permission_code = 'menu.auth'
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        sort_no         = VALUES(sort_no),
                        status          = 1;

-- 2. 页面权限：仅本人视图（首页 → 我的操作记录）
--    挂 menu.home 而不是 menu.auth：学生和企业 HR 没有"用户与权限"菜单，
--    挂过去他们的导航里就不会出现入口；首页是所有角色都有的菜单。
INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, parent_id, sort_no, status)
SELECT 'page.my.operation-log', '我的操作记录', 'PAGE', '/my/operation-logs', p.id, 90, 1
FROM sys_permission p
WHERE p.permission_code = 'menu.home'
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        parent_id       = VALUES(parent_id),
                        sort_no         = VALUES(sort_no),
                        status          = 1;

-- 3. 接口权限（父级是全量视图页面权限；两个入口共用）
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

-- 4. 授予全量视图：院系管理员 + 辅导员
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code IN ('page.system.operation-log', 'api.audit.operation-log.page')
LEFT JOIN sys_role_permission rp
  ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.role_code IN ('COLLEGE_ADMIN', 'COUNSELOR')
  AND rp.id IS NULL;

-- 5. 授予仅本人视图：企业 HR + 学生（同样需要接口权限才能查到自己的记录）
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code IN ('page.my.operation-log', 'api.audit.operation-log.page')
LEFT JOIN sys_role_permission rp
  ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.role_code IN ('HR', 'STUDENT')
  AND rp.id IS NULL;

-- 6. 清理历史遗留：如果之前（早期版本）把全量视图授给过 HR / 学生，这里收回，
--    保证"学生和 HR 只能进仅本人视图"，避免误点在学生端暴露全校日志。
DELETE rp
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.permission_code = 'page.system.operation-log'
  AND r.role_code IN ('HR', 'STUDENT');

-- 校验结果：页面与接口权限
SELECT p.permission_code, p.permission_name, p.permission_type, p.resource_path, p.parent_id, p.sort_no
FROM sys_permission p
WHERE p.permission_code IN ('page.system.operation-log', 'page.my.operation-log', 'api.audit.operation-log.page')
ORDER BY p.permission_type DESC, p.sort_no;

-- 校验结果：各角色拿到的授权
SELECT r.role_code, p.permission_code
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.permission_code IN ('page.system.operation-log', 'page.my.operation-log', 'api.audit.operation-log.page')
ORDER BY r.role_code, p.permission_code;
