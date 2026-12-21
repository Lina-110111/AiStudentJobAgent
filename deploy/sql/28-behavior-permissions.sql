-- =====================================================================
-- 行为采集 / 岗位推荐 / 实时大屏 / 个人看板（成员6 · 第三阶段）
-- 权限与菜单增量脚本，编号 28。
-- 执行前提：01-19 已执行（18 已新增 api.dashboard.personal）。
--
-- 重要：本脚本按当前 sys_permission 真实结构编写
--   (permission_code/permission_name/permission_type/resource_path/
--    http_method/parent_id/sort_no/status/deleted)。
--   只新增本模块权限并维护角色授权，不修改已有权限编码。
-- 幂等：权限唯一键 + ON DUPLICATE KEY UPDATE；角色授权幂等插入。
-- =====================================================================

USE ai_student_job_agent;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- 1. 页面权限（菜单 menu.dashboard / menu.job 已由 07/09 号脚本创建）
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path,
    http_method, parent_id, sort_no, status, deleted
)
VALUES
    ('page.dashboard.personal', '我的就业数据', 'PAGE',
        '/dashboard/personal', NULL, NULL, 140, 1, 0),
    ('page.dashboard.screen', '实时数据大屏', 'PAGE',
        '/screen/employment', NULL, NULL, 150, 1, 0),
    ('page.job.recommend', '智能岗位推荐', 'PAGE',
        '/jobs/recommendations', NULL, NULL, 145, 1, 0),

    ('api.behavior.event', '用户行为事件采集', 'API',
        '/api/v1/behavior/events', 'POST', NULL, 460, 1, 0),
    ('api.behavior.features', '我的实时兴趣特征', 'API',
        '/api/v1/behavior/features/me', 'GET', NULL, 470, 1, 0),
    ('api.recommendation.list', '行为驱动岗位推荐', 'API',
        '/api/v1/recommendations/jobs', 'GET', NULL, 480, 1, 0),
    ('api.dashboard.realtime', '实时大屏统计快照', 'API',
        '/api/v1/dashboard/realtime/snapshot', 'GET', NULL, 490, 1, 0),
    ('api.dashboard.wsTicket', '实时大屏WebSocket票据', 'API',
        '/api/v1/dashboard/ws-ticket', 'POST', NULL, 491, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

-- ---------------------------------------------------------------------
-- 2. 挂接父权限（页面挂菜单，接口挂页面）
-- ---------------------------------------------------------------------
UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.dashboard'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.dashboard.personal', 'page.dashboard.screen'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.job'
SET child.parent_id = parent.id
WHERE child.permission_code = 'page.job.recommend';

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.dashboard.personal'
SET child.parent_id = parent.id
WHERE child.permission_code IN ('api.behavior.features');

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.job.recommend'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.recommendation.list', 'api.behavior.event'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.dashboard.screen'
SET child.parent_id = parent.id
WHERE child.permission_code IN ('api.dashboard.realtime', 'api.dashboard.wsTicket');

-- ---------------------------------------------------------------------
-- 3. 学生：我的数据 + 岗位推荐 + 行为采集/特征查询
--    学生此前没有 menu.dashboard（07 号脚本只授给辅导员/管理员），
--    这里补齐菜单与个人页；就业看板页 page.dashboard.employment 仍不授权。
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
        'menu.dashboard',
        'page.dashboard.personal',
        'api.dashboard.personal',
        'page.job.recommend',
        'api.recommendation.list',
        'api.behavior.event',
        'api.behavior.features'
    )
WHERE role_row.role_code = 'STUDENT'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id), permission_id = VALUES(permission_id);

-- ---------------------------------------------------------------------
-- 4. 辅导员：我的数据（授权范围内学生聚合）+ 实时大屏 + 行为采集
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
        'page.dashboard.personal',
        'api.dashboard.personal',
        'page.dashboard.screen',
        'api.dashboard.realtime',
        'api.dashboard.wsTicket',
        'api.behavior.event'
    )
WHERE role_row.role_code = 'COUNSELOR'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id), permission_id = VALUES(permission_id);

-- ---------------------------------------------------------------------
-- 5. 院系管理员：同辅导员（数据范围由 DataScopeService 强制）
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
        'page.dashboard.personal',
        'api.dashboard.personal',
        'page.dashboard.screen',
        'api.dashboard.realtime',
        'api.dashboard.wsTicket',
        'api.behavior.event'
    )
WHERE role_row.role_code = 'COLLEGE_ADMIN'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id), permission_id = VALUES(permission_id);

-- ---------------------------------------------------------------------
-- 6. 企业 HR：仅采集其浏览行为（用于岗位热度统计），无推荐/大屏权限
-- ---------------------------------------------------------------------
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code = 'api.behavior.event'
WHERE role_row.role_code = 'HR'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id), permission_id = VALUES(permission_id);

COMMIT;

-- 执行后相关账号需重新登录（或刷新权限）以加载新菜单与按钮权限。
