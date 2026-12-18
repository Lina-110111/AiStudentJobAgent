-- =====================================================================
-- 全文检索模块（成员3）权限与菜单增量脚本
-- 索引：job_post、policy；接口：/api/v1/search/**
-- 幂等：sys_permission.code 唯一，sys_role_permission(role_id, permission_id) 唯一
-- 执行：mysql --database=ai_student_job_agent < deploy/sql/24-search-permissions.sql
-- =====================================================================
USE ai_student_job_agent;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 1. 菜单与页面（动态菜单由后端下发，前端按 code 渲染图标）
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('menu.search', '全文检索', 'MENU', '/search', NULL, 35, 'Search', NULL, '中文全文检索入口')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), sort_order = VALUES(sort_order),
                        icon = VALUES(icon), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('page.search', '检索页', 'PAGE', '/search',
        (SELECT id FROM (SELECT id FROM sys_permission WHERE code = 'menu.search') AS p), 10, NULL, NULL, '全文检索页面')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), parent_id = VALUES(parent_id),
                        sort_order = VALUES(sort_order), description = VALUES(description);

-- ---------------------------------------------------------------------
-- 2. 接口权限
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.search.jobs', '岗位全文检索', 'API', '/api/v1/search/jobs', NULL, 1, NULL, 'GET', '岗位中文全文检索')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), method = VALUES(method), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.search.policies', '政策全文检索', 'API', '/api/v1/search/policies', NULL, 2, NULL, 'GET', '政策中文全文检索')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), method = VALUES(method), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.search.index.status', '索引状态查询', 'API', '/api/v1/search/index/status', NULL, 3, NULL, 'GET', '查询 ES 索引状态')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), method = VALUES(method), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.search.index.rebuild', '索引重建', 'API', '/api/v1/search/index/*/rebuild', NULL, 4, NULL, 'POST', '重建岗位/政策 ES 索引')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), method = VALUES(method), description = VALUES(description);

-- ---------------------------------------------------------------------
-- 3. 角色授权
--    检索读权限（含菜单/页面）授予全部登录角色；索引重建仅授予院系管理员
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN (
    'menu.search', 'page.search',
    'api.search.jobs', 'api.search.policies', 'api.search.index.status'
)
WHERE r.role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code = 'api.search.index.rebuild'
WHERE r.role_code = 'COLLEGE_ADMIN'
ON DUPLICATE KEY UPDATE id = id;

SET FOREIGN_KEY_CHECKS = 1;
