USE ai_student_job_agent;

-- 智能简历模块（成员2）权限增量脚本。
-- 执行前提：已按顺序执行 01 至 15 号 SQL。
-- 本脚本只新增简历模块权限及角色权限关系，不修改已有权限编码，不创建或删除用户。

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
    ('menu.resume', '智能简历菜单', 'MENU', '/resumes', NULL, NULL, 30, 1, 0),

    ('page.resume.list', '我的简历页面', 'PAGE', '/resumes', NULL, NULL, 170, 1, 0),
    -- 详情/编辑页必须带具体简历 id，不能当侧边栏菜单直达（否则会跳到 /resumes/:id 这种占位路径），
    -- 因此 resource_path 留空，只从「我的简历」列表里点行进入
    ('page.resume.detail', '简历详情与诊断页面', 'PAGE', NULL, NULL, NULL, 180, 1, 0),
    ('page.resume.edit', '简历在线编辑页面', 'PAGE', NULL, NULL, NULL, 190, 1, 0),

    ('button.resume.upload', '上传简历', 'BUTTON', NULL, NULL, NULL, 310, 1, 0),
    ('button.resume.parse', '解析简历', 'BUTTON', NULL, NULL, NULL, 320, 1, 0),
    ('button.resume.diagnose', '简历 AI 诊断', 'BUTTON', NULL, NULL, NULL, 330, 1, 0),
    ('button.resume.edit', '在线编辑简历', 'BUTTON', NULL, NULL, NULL, 340, 1, 0),
    ('button.resume.delete', '删除简历', 'BUTTON', NULL, NULL, NULL, 350, 1, 0),
    ('button.resume.version', '查看简历版本', 'BUTTON', NULL, NULL, NULL, 360, 1, 0),

    ('api.resume.upload', '上传简历', 'API', '/api/v1/resumes/upload', 'POST', NULL, 560, 1, 0),
    ('api.resume.page', '分页查询简历', 'API', '/api/v1/resumes/page', 'GET', NULL, 570, 1, 0),
    ('api.resume.templates', '查询简历模板', 'API', '/api/v1/resumes/templates', 'GET', NULL, 580, 1, 0),
    ('api.resume.detail', '查看简历详情', 'API', '/api/v1/resumes/{id}', 'GET', NULL, 590, 1, 0),
    ('api.resume.update', '保存在线编辑内容', 'API', '/api/v1/resumes/{id}', 'PUT', NULL, 600, 1, 0),
    ('api.resume.delete', '删除简历', 'API', '/api/v1/resumes/{id}', 'DELETE', NULL, 610, 1, 0),
    ('api.resume.parse', '解析简历', 'API', '/api/v1/resumes/{id}/parse', 'POST', NULL, 620, 1, 0),
    ('api.resume.diagnose', '简历 AI 诊断', 'API', '/api/v1/resumes/{id}/diagnose', 'POST', NULL, 630, 1, 0),
    ('api.resume.report', '查看诊断报告', 'API', '/api/v1/resumes/{id}/report', 'GET', NULL, 640, 1, 0),
    ('api.resume.version.page', '查看历史版本', 'API', '/api/v1/resumes/{id}/versions', 'GET', NULL, 650, 1, 0),
    ('api.resume.version.detail', '查看指定版本内容', 'API', '/api/v1/resumes/{id}/versions/{versionNo}', 'GET', NULL, 660, 1, 0),
    ('api.resume.file', '预览或下载简历原文件', 'API', '/api/v1/resumes/{id}/file', 'GET', NULL, 670, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.resume'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.resume.list',
    'page.resume.detail',
    'page.resume.edit'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.resume.list'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.resume.upload',
    'button.resume.parse',
    'button.resume.diagnose',
    'button.resume.delete',
    'api.resume.upload',
    'api.resume.page',
    'api.resume.templates',
    'api.resume.parse',
    'api.resume.diagnose',
    'api.resume.delete'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.resume.detail'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.resume.version',
    'api.resume.detail',
    'api.resume.report',
    'api.resume.version.page',
    'api.resume.version.detail',
    'api.resume.file'
);

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.resume.edit'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.resume.edit',
    'api.resume.update'
);

-- 学生：上传、解析、诊断、在线编辑、版本查看，全部只作用于本人简历。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'menu.resume',
    'page.resume.list',
    'page.resume.detail',
    'page.resume.edit',
    'button.resume.upload',
    'button.resume.parse',
    'button.resume.diagnose',
    'button.resume.edit',
    'button.resume.delete',
    'button.resume.version',
    'api.resume.upload',
    'api.resume.page',
    'api.resume.templates',
    'api.resume.detail',
    'api.resume.update',
    'api.resume.delete',
    'api.resume.parse',
    'api.resume.diagnose',
    'api.resume.report',
    'api.resume.version.page',
    'api.resume.version.detail',
    'api.resume.file'
)
WHERE role_row.role_code = 'STUDENT'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 辅导员、院系管理员：在数据范围内只读查看学生简历与诊断报告，不提供编辑和诊断权限。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'menu.resume',
    'page.resume.list',
    'page.resume.detail',
    'api.resume.page',
    'api.resume.templates',
    'api.resume.detail',
    'api.resume.report',
    'api.resume.version.page',
    'api.resume.file'
)
WHERE role_row.role_code IN ('COUNSELOR', 'COLLEGE_ADMIN')
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

COMMIT;