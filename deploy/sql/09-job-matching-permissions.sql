USE ai_student_job_agent;

-- 岗位匹配与申请模块（成员3）权限增量脚本。
-- 执行前提：已按顺序执行 01 至 08 号 SQL。
-- 本脚本只新增岗位模块权限及角色权限关系，不修改已有权限编码，不创建或删除用户。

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
    ('menu.job', '岗位匹配菜单', 'MENU', '/jobs', NULL, NULL, 20, 1, 0),

    ('page.job.list', '岗位广场页面', 'PAGE', '/jobs', NULL, NULL, 140, 1, 0),
    ('page.job.management', '岗位管理页面', 'PAGE', '/jobs/manage', NULL, NULL, 150, 1, 0),
    ('page.job.applications', '岗位申请页面', 'PAGE', '/jobs/applications', NULL, NULL, 160, 1, 0),

    ('button.job.create', '发布岗位', 'BUTTON', NULL, NULL, NULL, 240, 1, 0),
    ('button.job.update', '编辑与上下架岗位', 'BUTTON', NULL, NULL, NULL, 250, 1, 0),
    ('button.job.delete', '删除岗位', 'BUTTON', NULL, NULL, NULL, 260, 1, 0),
    ('button.job.match', '岗位匹配', 'BUTTON', NULL, NULL, NULL, 270, 1, 0),
    ('button.job.apply', '申请岗位', 'BUTTON', NULL, NULL, NULL, 280, 1, 0),
    ('button.job.application.status', '处理岗位申请', 'BUTTON', NULL, NULL, NULL, 290, 1, 0),
    ('button.job.application.withdraw', '撤回岗位申请', 'BUTTON', NULL, NULL, NULL, 300, 1, 0),

    ('api.job.page', '分页查询岗位', 'API', '/api/v1/jobs/page', 'GET', NULL, 450, 1, 0),
    ('api.job.detail', '查看岗位详情', 'API', '/api/v1/jobs/{id}', 'GET', NULL, 460, 1, 0),
    ('api.job.companies', '查询岗位所属企业', 'API', '/api/v1/jobs/companies', 'GET', NULL, 470, 1, 0),
    ('api.job.create', '发布岗位', 'API', '/api/v1/jobs', 'POST', NULL, 480, 1, 0),
    ('api.job.update', '编辑与上下架岗位', 'API', '/api/v1/jobs/{id}', 'PUT', NULL, 490, 1, 0),
    ('api.job.delete', '删除岗位', 'API', '/api/v1/jobs/{id}', 'DELETE', NULL, 500, 1, 0),
    ('api.job.match', '计算岗位匹配度', 'API', '/api/v1/jobs/{id}/match', 'POST', NULL, 510, 1, 0),
    ('api.job.apply', '申请岗位', 'API', '/api/v1/jobs/{id}/apply', 'POST', NULL, 520, 1, 0),
    ('api.job.application.page', '查询岗位申请', 'API', '/api/v1/jobs/applications', 'GET', NULL, 530, 1, 0),
    ('api.job.application.status', '处理岗位申请', 'API', '/api/v1/jobs/applications/{id}/status', 'PUT', NULL, 540, 1, 0),
    ('api.job.application.withdraw', '撤回岗位申请', 'API', '/api/v1/jobs/applications/{id}/withdraw', 'POST', NULL, 550, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.job'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.job.list',
    'page.job.management',
    'page.job.applications'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.job.list'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.job.match',
    'button.job.apply',
    'api.job.page',
    'api.job.detail',
    'api.job.match',
    'api.job.apply'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.job.management'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.job.create',
    'button.job.update',
    'button.job.delete',
    'api.job.companies',
    'api.job.create',
    'api.job.update',
    'api.job.delete'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.job.applications'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.job.application.status',
    'button.job.application.withdraw',
    'api.job.application.page',
    'api.job.application.status',
    'api.job.application.withdraw'
);

-- 学生：浏览岗位、计算匹配度、提交和撤回自己的申请。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'menu.job',
    'page.job.list',
    'page.job.applications',
    'button.job.match',
    'button.job.apply',
    'button.job.application.withdraw',
    'api.job.page',
    'api.job.detail',
    'api.job.match',
    'api.job.apply',
    'api.job.application.page',
    'api.job.application.withdraw'
)
WHERE role_row.role_code = 'STUDENT'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 企业 HR、辅导员：发布和维护岗位，并处理数据范围内的申请。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'menu.job',
    'page.job.list',
    'page.job.management',
    'page.job.applications',
    'button.job.create',
    'button.job.update',
    'button.job.delete',
    'button.job.application.status',
    'api.job.page',
    'api.job.detail',
    'api.job.companies',
    'api.job.create',
    'api.job.update',
    'api.job.delete',
    'api.job.application.page',
    'api.job.application.status'
)
WHERE role_row.role_code IN ('HR', 'COUNSELOR')
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 院系管理员：按本院数据范围监督岗位和申请，不直接修改招聘数据。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'menu.job',
    'page.job.list',
    'page.job.management',
    'page.job.applications',
    'api.job.page',
    'api.job.detail',
    'api.job.companies',
    'api.job.application.page'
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
