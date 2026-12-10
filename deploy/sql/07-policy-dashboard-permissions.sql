USE ai_student_job_agent;

-- 政策问答与就业数据模块（成员6）权限增量脚本。
-- 执行前提：已执行 01 至 06 号 SQL。
-- 本脚本只新增菜单、页面、按钮、接口权限及角色权限关系，
-- 不修改已有权限编码，不创建或删除用户。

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
    ('menu.policy', '政策问答菜单', 'MENU', '/policies', NULL, NULL, 30, 1, 0),
    ('menu.dashboard', '就业数据菜单', 'MENU', '/dashboard', NULL, NULL, 40, 1, 0),

    ('page.policy.list', '政策中心页面', 'PAGE', '/policies', NULL, NULL, 100, 1, 0),
    ('page.policy.qa', '政策智能问答页面', 'PAGE', '/policies/qa', NULL, NULL, 110, 1, 0),
    ('page.policy.management', '政策管理页面', 'PAGE', '/policies/manage', NULL, NULL, 120, 1, 0),
    ('page.dashboard.employment', '就业数据看板页面', 'PAGE', '/dashboard/employment', NULL, NULL, 130, 1, 0),

    ('button.policy.create', '新增政策', 'BUTTON', NULL, NULL, NULL, 200, 1, 0),
    ('button.policy.update', '编辑政策', 'BUTTON', NULL, NULL, NULL, 210, 1, 0),
    ('button.policy.status', '政策上下架', 'BUTTON', NULL, NULL, NULL, 220, 1, 0),
    ('button.policy.chunks', '重建知识片段', 'BUTTON', NULL, NULL, NULL, 230, 1, 0),

    ('api.policy.page', '分页查询政策', 'API',
        '/api/v1/policies/page', 'GET', NULL, 300, 1, 0),
    ('api.policy.categories', '查询政策分类', 'API',
        '/api/v1/policies/categories', 'GET', NULL, 310, 1, 0),
    ('api.policy.search', '搜索政策', 'API',
        '/api/v1/policies/search', 'GET', NULL, 320, 1, 0),
    ('api.policy.detail', '查看政策详情', 'API',
        '/api/v1/policies/{id}', 'GET', NULL, 330, 1, 0),
    ('api.policy.qa', '政策智能问答', 'API',
        '/api/v1/policies/qa', 'POST', NULL, 340, 1, 0),
    ('api.policy.qa.history', '查询问答历史', 'API',
        '/api/v1/policies/qa/history', 'GET', NULL, 350, 1, 0),
    ('api.policy.create', '新增政策', 'API',
        '/api/v1/policies', 'POST', NULL, 360, 1, 0),
    ('api.policy.update', '编辑政策', 'API',
        '/api/v1/policies/{id}', 'PUT', NULL, 370, 1, 0),
    ('api.policy.status', '政策上下架', 'API',
        '/api/v1/policies/{id}/status', 'PUT', NULL, 380, 1, 0),
    ('api.policy.chunks.rebuild', '重建知识片段', 'API',
        '/api/v1/policies/{id}/chunks/rebuild', 'POST', NULL, 390, 1, 0),

    ('api.dashboard.overview', '就业看板概览', 'API',
        '/api/v1/dashboard/overview', 'GET', NULL, 400, 1, 0),
    ('api.dashboard.employment-rate', '就业率统计', 'API',
        '/api/v1/dashboard/employment-rate', 'GET', NULL, 410, 1, 0),
    ('api.dashboard.industry-distribution', '行业分布统计', 'API',
        '/api/v1/dashboard/industry-distribution', 'GET', NULL, 420, 1, 0),
    ('api.dashboard.salary-analysis', '薪资分析统计', 'API',
        '/api/v1/dashboard/salary-analysis', 'GET', NULL, 430, 1, 0),
    ('api.dashboard.application-trend', '岗位申请趋势', 'API',
        '/api/v1/dashboard/application-trend', 'GET', NULL, 440, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

-- 页面权限挂到菜单下。
UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.policy'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.policy.list',
    'page.policy.qa',
    'page.policy.management'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.dashboard'
SET child.parent_id = parent.id
WHERE child.permission_code = 'page.dashboard.employment';

-- 按钮与接口权限挂到页面下。
UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.policy.list'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.policy.page',
    'api.policy.categories',
    'api.policy.search',
    'api.policy.detail'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.policy.qa'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.policy.qa',
    'api.policy.qa.history'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.policy.management'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.policy.create',
    'button.policy.update',
    'button.policy.status',
    'button.policy.chunks',
    'api.policy.create',
    'api.policy.update',
    'api.policy.status',
    'api.policy.chunks.rebuild'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.dashboard.employment'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.dashboard.overview',
    'api.dashboard.employment-rate',
    'api.dashboard.industry-distribution',
    'api.dashboard.salary-analysis',
    'api.dashboard.application-trend'
);

-- 学生与企业 HR：政策浏览与问答。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.policy',
        'page.policy.list',
        'page.policy.qa',
        'api.policy.page',
        'api.policy.categories',
        'api.policy.search',
        'api.policy.detail',
        'api.policy.qa',
        'api.policy.qa.history'
    )
WHERE role_row.role_code IN ('STUDENT', 'HR')
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 辅导员：政策浏览问答 + 就业数据看板。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.policy',
        'page.policy.list',
        'page.policy.qa',
        'api.policy.page',
        'api.policy.categories',
        'api.policy.search',
        'api.policy.detail',
        'api.policy.qa',
        'api.policy.qa.history',
        'menu.dashboard',
        'page.dashboard.employment',
        'api.dashboard.overview',
        'api.dashboard.employment-rate',
        'api.dashboard.industry-distribution',
        'api.dashboard.salary-analysis',
        'api.dashboard.application-trend'
    )
WHERE role_row.role_code = 'COUNSELOR'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 院系管理员：辅导员全部权限 + 政策管理。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.policy',
        'page.policy.list',
        'page.policy.qa',
        'page.policy.management',
        'api.policy.page',
        'api.policy.categories',
        'api.policy.search',
        'api.policy.detail',
        'api.policy.qa',
        'api.policy.qa.history',
        'button.policy.create',
        'button.policy.update',
        'button.policy.status',
        'button.policy.chunks',
        'api.policy.create',
        'api.policy.update',
        'api.policy.status',
        'api.policy.chunks.rebuild',
        'menu.dashboard',
        'page.dashboard.employment',
        'api.dashboard.overview',
        'api.dashboard.employment-rate',
        'api.dashboard.industry-distribution',
        'api.dashboard.salary-analysis',
        'api.dashboard.application-trend'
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
