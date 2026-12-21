USE ai_student_job_agent;

-- AI 面试训练模块权限脚本（成员5 / feature/ai-interview）。
-- 执行前提：先执行 01–05 基础脚本，再执行 13-interview.sql（建表）。
-- 职责：写入面试模块的菜单、页面、接口权限，并授权给 STUDENT 角色。
-- 可重复执行：权限使用唯一键 + ON DUPLICATE KEY UPDATE，角色授权使用 INSERT ... ON DUPLICATE KEY UPDATE。
-- 编号说明：06–07 政策、08–09 岗位、10–12 实习，本模块顺延为 13、14，最终以组长统一编号为准。

-- ============================================================
-- 一、模块权限
-- ============================================================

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
    ('menu.interview', 'AI面试训练菜单', 'MENU', '/interview', NULL, NULL, 50, 1, 0),

    ('page.interview.create', '面试创建页面', 'PAGE', '/interview/create', NULL, NULL, 70, 1, 0),
    ('page.interview.room', '面试答题页面', 'PAGE', '/interview/room/:id', NULL, NULL, 71, 1, 0),
    ('page.interview.report', '面试报告页面', 'PAGE', '/interview/report/:id', NULL, NULL, 72, 1, 0),
    ('page.interview.history', '面试历史页面', 'PAGE', '/interview/history', NULL, NULL, 73, 1, 0),

    ('api.interview.create', '创建面试训练', 'API',
        '/api/v1/interviews/sessions', 'POST', NULL, 220, 1, 0),
    ('api.interview.detail', '查询面试训练详情', 'API',
        '/api/v1/interviews/sessions/{id}', 'GET', NULL, 221, 1, 0),
    ('api.interview.questions', '获取面试问题', 'API',
        '/api/v1/interviews/sessions/{id}/questions', 'GET', NULL, 222, 1, 0),
    ('api.interview.answer', '提交面试回答', 'API',
        '/api/v1/interviews/sessions/{id}/answers', 'POST', NULL, 223, 1, 0),
    ('api.interview.evaluate', 'AI评价面试回答', 'API',
        '/api/v1/interviews/sessions/{id}/evaluate', 'POST', NULL, 224, 1, 0),
    ('api.interview.report', '查看面试训练报告', 'API',
        '/api/v1/interviews/sessions/{id}/report', 'GET', NULL, 225, 1, 0),
    ('api.interview.page', '分页查询面试历史', 'API',
        '/api/v1/interviews/sessions/page', 'GET', NULL, 226, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

-- 答题页与报告页不作为侧边栏菜单展示：创建训练后自动进入答题页，答题完成进入报告页。
-- 这里只把 parent_id 置空（脱离菜单树），权限记录本身保留，路由守卫与按钮校验仍可用。
UPDATE sys_permission
SET parent_id = NULL
WHERE permission_code IN (
    'page.interview.room',
    'page.interview.report'
);

-- 页面归属面试训练菜单（仅创建页与历史页作为菜单入口）
UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'menu.interview'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.interview.create',
    'page.interview.history'
);

-- 接口归属对应页面
UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.interview.create'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.interview.create'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.interview.room'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.interview.detail',
    'api.interview.questions',
    'api.interview.answer'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.interview.report'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.interview.report',
    'api.interview.evaluate'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.interview.history'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.interview.page'
);

-- ============================================================
-- 二、角色授权
-- ============================================================

-- 学生：创建训练、答题、查看本人报告与历史
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.interview',
        'page.interview.create',
        'page.interview.room',
        'page.interview.report',
        'page.interview.history',
        'api.interview.create',
        'api.interview.detail',
        'api.interview.questions',
        'api.interview.answer',
        'api.interview.evaluate',
        'api.interview.report',
        'api.interview.page'
    )
WHERE role_row.role_code = 'STUDENT'
  AND role_row.deleted = 0
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

-- 执行后需重新登录或刷新权限缓存，菜单与接口权限才会生效。
