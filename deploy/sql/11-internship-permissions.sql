USE ai_student_job_agent;

-- 实习管理模块权限脚本（成员4 / feature/internship）。
-- 执行前提：先执行 01–05 基础脚本，再执行 10-internship.sql（建表与流程种子）。
-- 职责：写入实习模块的菜单、页面、接口权限，并按 STUDENT / COUNSELOR / HR / COLLEGE_ADMIN 四个角色授权。
-- 可重复执行：权限使用唯一键 + ON DUPLICATE KEY UPDATE，角色授权使用 INSERT ... ON DUPLICATE KEY UPDATE。
-- 编号说明：06、07 为政策模块，08、09 为岗位模块，本模块顺延为 10、11，最终以组长统一编号为准。

-- ============================================================
-- 四、模块权限与角色授权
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
    ('menu.internship', '实习管理菜单', 'MENU', '/internship', NULL, NULL, 30, 1, 0),

    ('page.internship.my', '我的实习页面', 'PAGE', '/internship/my', NULL, NULL, 60, 1, 0),
    ('page.internship.approval', '实习审批页面', 'PAGE', '/internship/approval', NULL, NULL, 61, 1, 0),
    ('page.internship.detail', '实习详情页面', 'PAGE', '/internship/:id', NULL, NULL, 62, 1, 0),
    ('page.internship.evaluation', '实习评价页面', 'PAGE', '/internship/evaluation', NULL, NULL, 64, 1, 0),

    ('api.internship.create', '提交实习申请', 'API',
        '/api/v1/internships', 'POST', NULL, 200, 1, 0),
    ('api.internship.page', '分页查询实习申请', 'API',
        '/api/v1/internships/page', 'GET', NULL, 201, 1, 0),
    ('api.internship.detail', '查询实习详情', 'API',
        '/api/v1/internships/{id}', 'GET', NULL, 202, 1, 0),
    ('api.internship.update', '修改实习申请', 'API',
        '/api/v1/internships/{id}', 'PUT', NULL, 203, 1, 0),
    ('api.internship.resubmit', '重新提交实习申请', 'API',
        '/api/v1/internships/{id}/resubmit', 'POST', NULL, 204, 1, 0),
    ('api.internship.approve', '审批通过', 'API',
        '/api/v1/internships/{id}/approve', 'POST', NULL, 205, 1, 0),
    ('api.internship.return', '退回实习申请', 'API',
        '/api/v1/internships/{id}/return', 'POST', NULL, 206, 1, 0),
    ('api.internship.reject', '驳回实习申请', 'API',
        '/api/v1/internships/{id}/reject', 'POST', NULL, 207, 1, 0),
    ('api.internship.complete', '结束实习', 'API',
        '/api/v1/internships/{id}/complete', 'POST', NULL, 213, 1, 0),
    ('api.internship.log.create', '提交实习日志', 'API',
        '/api/v1/internships/{id}/logs', 'POST', NULL, 208, 1, 0),
    ('api.internship.log.page', '查询实习日志', 'API',
        '/api/v1/internships/{id}/logs', 'GET', NULL, 209, 1, 0),
    ('api.internship.log.review', '批阅实习日志', 'API',
        '/api/v1/internships/logs/{logId}/review', 'POST', NULL, 210, 1, 0),
    ('api.internship.evaluation.create', '提交实习评价', 'API',
        '/api/v1/internships/{id}/evaluations', 'POST', NULL, 211, 1, 0),
    ('api.internship.evaluation.summary', '查询三方评价汇总', 'API',
        '/api/v1/internships/{id}/summary', 'GET', NULL, 212, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

-- 页面归属实习管理菜单
UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'menu.internship'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'page.internship.my',
    'page.internship.approval',
    'page.internship.detail',
    'page.internship.evaluation'
);

-- 接口归属对应页面
UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.my'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.internship.create',
    'api.internship.update',
    'api.internship.resubmit'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.approval'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.internship.approve',
    'api.internship.return',
    'api.internship.reject'
);

-- 实习日志接口归属实习详情页（独立「实习日志」板块已下线，日志保留在详情页 tab 内）
UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.detail'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.internship.log.create',
    'api.internship.log.page',
    'api.internship.log.review'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.evaluation'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.internship.evaluation.create',
    'api.internship.evaluation.summary'
);

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.detail'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'api.internship.page',
    'api.internship.detail',
    'api.internship.complete'
);

-- ============================================================
-- 五、角色授权
-- ============================================================

-- 学生：提交、查看本人、修改重提、日志、评价
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.internship',
        'page.internship.my',
        'page.internship.detail',
        'page.internship.evaluation',
        'api.internship.create',
        'api.internship.page',
        'api.internship.detail',
        'api.internship.update',
        'api.internship.resubmit',
        'api.internship.complete',
        'api.internship.log.create',
        'api.internship.log.page',
        'api.internship.evaluation.create',
        'api.internship.evaluation.summary'
    )
WHERE role_row.role_code = 'STUDENT'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 辅导员：查看授权范围、审批、批阅、校方评价
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.internship',
        'page.internship.approval',
        'page.internship.detail',
        'page.internship.evaluation',
        'api.internship.page',
        'api.internship.detail',
        'api.internship.approve',
        'api.internship.return',
        'api.internship.reject',
        'api.internship.log.page',
        'api.internship.log.review',
        'api.internship.complete',
        'api.internship.evaluation.create',
        'api.internship.evaluation.summary'
    )
WHERE role_row.role_code = 'COUNSELOR'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 企业 HR：企业导师审批、批阅、企业评价
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.internship',
        'page.internship.approval',
        'page.internship.detail',
        'page.internship.evaluation',
        'api.internship.page',
        'api.internship.detail',
        'api.internship.approve',
        'api.internship.return',
        'api.internship.reject',
        'api.internship.log.page',
        'api.internship.log.review',
        'api.internship.evaluation.create',
        'api.internship.evaluation.summary'
    )
WHERE role_row.role_code = 'HR'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- 院系管理员：院系范围全流程
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.internship',
        'page.internship.my',
        'page.internship.approval',
        'page.internship.detail',
        'page.internship.evaluation',
        'api.internship.create',
        'api.internship.page',
        'api.internship.detail',
        'api.internship.update',
        'api.internship.resubmit',
        'api.internship.approve',
        'api.internship.return',
        'api.internship.reject',
        'api.internship.log.create',
        'api.internship.log.page',
        'api.internship.log.review',
        'api.internship.complete',
        'api.internship.evaluation.create',
        'api.internship.evaluation.summary'
    )
WHERE role_row.role_code = 'COLLEGE_ADMIN'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- ============================================================
-- 六、下线「实习日志」独立板块
-- 组长确认该板块不再需要：移除页面权限与角色授权，日志功能保留在实习详情页的「实习日志」tab
-- （接口权限 api.internship.log.* 已在上方改挂到 page.internship.detail 下）
-- ============================================================

DELETE rp FROM sys_role_permission rp
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.permission_code = 'page.internship.log';

DELETE FROM sys_permission WHERE permission_code = 'page.internship.log';

COMMIT;
