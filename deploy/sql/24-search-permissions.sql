-- =====================================================================
-- 全文检索模块（成员3）权限与菜单增量脚本
-- 索引：job_post、policy；接口：/api/v1/search/**
-- 幂等：sys_permission.permission_code 唯一，sys_role_permission(role_id, permission_id) 唯一
-- 执行：mysql --database=ai_student_job_agent < deploy/sql/24-search-permissions.sql
-- 说明：权限表结构对齐 02-create-tables.sql（permission_code/permission_name/
--       permission_type/resource_path/http_method/sort_no/status/deleted）。
--       菜单图标由前端 AppLayout.vue 按 permission_code 映射，库中不存 icon。
-- =====================================================================
USE ai_student_job_agent;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 1. 菜单与页面（动态菜单由后端下发，前端按 code 渲染图标）
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('menu.search', '全文检索', 'MENU', '/search',
        NULL, NULL, 35, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    deleted = VALUES(deleted);

INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('page.search', '检索页', 'PAGE', '/search', NULL,
        (SELECT id FROM (
            SELECT id FROM sys_permission WHERE permission_code = 'menu.search'
        ) AS parent_permission),
        10, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    parent_id = VALUES(parent_id),
    sort_no = VALUES(sort_no),
    status = VALUES(status),
    deleted = VALUES(deleted);

-- ---------------------------------------------------------------------
-- 2. 接口权限
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('api.search.jobs', '岗位全文检索', 'API', '/api/v1/search/jobs',
        'GET', NULL, 1, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    status = VALUES(status),
    deleted = VALUES(deleted);

INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('api.search.policies', '政策全文检索', 'API', '/api/v1/search/policies',
        'GET', NULL, 2, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    status = VALUES(status),
    deleted = VALUES(deleted);

INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('api.search.index.status', '索引状态查询', 'API', '/api/v1/search/index/status',
        'GET', NULL, 3, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    status = VALUES(status),
    deleted = VALUES(deleted);

INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES ('api.search.index.rebuild', '索引重建', 'API', '/api/v1/search/index/*/rebuild',
        'POST', NULL, 4, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    status = VALUES(status),
    deleted = VALUES(deleted);

-- ---------------------------------------------------------------------
-- 3. 角色授权
--    检索读权限（含菜单/页面）授予全部登录角色；索引重建仅授予院系管理员
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.permission_code IN (
    'menu.search', 'page.search',
    'api.search.jobs', 'api.search.policies', 'api.search.index.status'
)
WHERE r.role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
  AND r.status = 1 AND r.deleted = 0
  AND p.status = 1 AND p.deleted = 0
ON DUPLICATE KEY UPDATE role_id = role_id;

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.permission_code = 'api.search.index.rebuild'
WHERE r.role_code = 'COLLEGE_ADMIN'
  AND r.status = 1 AND r.deleted = 0
  AND p.status = 1 AND p.deleted = 0
ON DUPLICATE KEY UPDATE role_id = role_id;

SET FOREIGN_KEY_CHECKS = 1;
