USE ai_student_job_agent;

-- 实习管理模块数据库脚本（成员4 / feature/internship）。
-- 执行前提：已按顺序执行 01–07（06、07 为政策问答模块脚本，与本模块无依赖）。
-- 本脚本只新增实习与轻量工作流相关表、流程种子数据和模块权限，不修改任何公共表结构。
-- 可重复执行：建表使用 IF NOT EXISTS，种子数据使用唯一键 + ON DUPLICATE KEY UPDATE。
-- 文件编号 08：06、07 已被政策问答模块占用，本脚本顺延为 08，最终以组长统一编号为准。

-- ============================================================
-- 一、实习申请与轻量工作流
-- ============================================================

CREATE TABLE IF NOT EXISTS internship_application (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id BIGINT NOT NULL COMMENT '申请学生用户ID',
    company_name VARCHAR(200) NOT NULL COMMENT '实习单位名称',
    position_name VARCHAR(150) NOT NULL COMMENT '实习岗位名称',
    mentor_id BIGINT NULL COMMENT '企业导师用户ID，可为空',
    mentor_name VARCHAR(50) NULL COMMENT '企业导师姓名',
    counselor_id BIGINT NULL COMMENT '负责辅导员用户ID',
    start_date DATE NOT NULL COMMENT '实习开始日期',
    end_date DATE NOT NULL COMMENT '实习结束日期',
    description TEXT NULL COMMENT '实习内容说明',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_REVIEW/RETURNED/PASSED/REJECTED/COMPLETED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_internship_student (student_id, status),
    KEY idx_internship_status (status),
    KEY idx_internship_counselor (counselor_id, status),
    KEY idx_internship_mentor (mentor_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实习申请表';

CREATE TABLE IF NOT EXISTS workflow_definition (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    process_code VARCHAR(50) NOT NULL COMMENT '流程编码',
    process_name VARCHAR(100) NOT NULL COMMENT '流程名称',
    description VARCHAR(255) NULL COMMENT '流程说明',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_workflow_definition_code (process_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程定义表';

CREATE TABLE IF NOT EXISTS workflow_instance (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    definition_id BIGINT NOT NULL COMMENT '流程定义ID',
    business_type VARCHAR(50) NOT NULL COMMENT '业务类型，如 INTERNSHIP',
    business_id BIGINT NOT NULL COMMENT '业务记录ID',
    current_node_code VARCHAR(100) NULL COMMENT '当前节点编码',
    current_assignee_id BIGINT NULL COMMENT '当前处理人用户ID，可为空表示按角色+数据范围认领',
    status VARCHAR(30) NOT NULL COMMENT 'RUNNING/RETURNED/PASSED/REJECTED/CANCELLED',
    started_at DATETIME NULL COMMENT '流程开始时间',
    finished_at DATETIME NULL COMMENT '流程结束时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_workflow_business (business_type, business_id),
    KEY idx_workflow_assignee (current_assignee_id, status),
    KEY idx_workflow_node (current_node_code, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程实例表';

CREATE TABLE IF NOT EXISTS workflow_node (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    definition_id BIGINT NOT NULL COMMENT '流程定义ID',
    node_code VARCHAR(100) NOT NULL COMMENT '节点编码',
    node_name VARCHAR(100) NOT NULL COMMENT '节点名称',
    node_order INT NOT NULL DEFAULT 0 COMMENT '节点顺序',
    approver_role VARCHAR(30) NULL COMMENT '审批角色编码',
    prev_node_code VARCHAR(100) NULL COMMENT '上一节点',
    next_node_code VARCHAR(100) NULL COMMENT '下一节点',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_workflow_node (definition_id, node_code),
    KEY idx_workflow_node_order (definition_id, node_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程节点定义表';

CREATE TABLE IF NOT EXISTS workflow_approval_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    instance_id BIGINT NOT NULL COMMENT '流程实例ID',
    node_code VARCHAR(100) NOT NULL COMMENT '审批节点编码',
    approver_id BIGINT NOT NULL COMMENT '审批人用户ID',
    `action` VARCHAR(30) NOT NULL COMMENT 'SUBMIT/APPROVE/RETURN/REJECT/RESUBMIT',
    `comment` VARCHAR(500) NULL COMMENT '审批意见',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_approval_instance (instance_id, created_at),
    KEY idx_approval_approver (approver_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审批记录表，只增不改';

-- ============================================================
-- 二、实习日志与三方评价
-- ============================================================

CREATE TABLE IF NOT EXISTS internship_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    internship_id BIGINT NOT NULL COMMENT '实习申请ID',
    student_id BIGINT NOT NULL COMMENT '学生用户ID',
    log_date DATE NOT NULL COMMENT '日志日期',
    content TEXT NOT NULL COMMENT '日志内容',
    review_comment VARCHAR(500) NULL COMMENT '批阅意见',
    reviewer_id BIGINT NULL COMMENT '批阅人用户ID',
    reviewed_at DATETIME NULL COMMENT '批阅时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_internship_log_date (internship_id, log_date),
    KEY idx_internship_log_student (student_id, log_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实习日志表';

CREATE TABLE IF NOT EXISTS internship_evaluation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    internship_id BIGINT NOT NULL COMMENT '实习申请ID',
    evaluator_id BIGINT NOT NULL COMMENT '评价人用户ID',
    evaluator_type VARCHAR(20) NOT NULL COMMENT 'STUDENT/COMPANY/SCHOOL',
    score DECIMAL(5,2) NOT NULL COMMENT '评分，0-100',
    `comment` VARCHAR(1000) NULL COMMENT '评价内容',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_internship_evaluator (internship_id, evaluator_type, evaluator_id),
    KEY idx_internship_evaluation_type (internship_id, evaluator_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实习三方评价表';

-- ============================================================
-- 三、流程定义与节点种子数据
-- ============================================================

START TRANSACTION;

INSERT INTO workflow_definition (
    process_code,
    process_name,
    description,
    status,
    deleted
)
VALUES (
    'INTERNSHIP_APPROVAL',
    '实习申请审批流程',
    '学生提交 → 企业导师审批 → 辅导员审批 → 院系管理员审批 → 通过',
    1,
    0
)
ON DUPLICATE KEY UPDATE
    process_name = VALUES(process_name),
    description = VALUES(description),
    status = 1,
    deleted = 0;

INSERT INTO workflow_node (
    definition_id,
    node_code,
    node_name,
    node_order,
    approver_role,
    prev_node_code,
    next_node_code,
    status,
    deleted
)
SELECT definition_row.id, node_row.node_code, node_row.node_name,
       node_row.node_order, node_row.approver_role,
       node_row.prev_node_code, node_row.next_node_code, 1, 0
FROM workflow_definition definition_row
JOIN (
    SELECT 'COMPANY_REVIEW' AS node_code, '企业导师审批' AS node_name, 1 AS node_order,
           'HR' AS approver_role, NULL AS prev_node_code, 'COUNSELOR_REVIEW' AS next_node_code
    UNION ALL
    SELECT 'COUNSELOR_REVIEW', '辅导员审批', 2, 'COUNSELOR', 'COMPANY_REVIEW', 'COLLEGE_REVIEW'
    UNION ALL
    SELECT 'COLLEGE_REVIEW', '院系管理员审批', 3, 'COLLEGE_ADMIN', 'COUNSELOR_REVIEW', 'END'
    UNION ALL
    SELECT 'END', '流程结束', 4, NULL, 'COLLEGE_REVIEW', NULL
) node_row
WHERE definition_row.process_code = 'INTERNSHIP_APPROVAL'
ON DUPLICATE KEY UPDATE
    node_name = VALUES(node_name),
    node_order = VALUES(node_order),
    approver_role = VALUES(approver_role),
    prev_node_code = VALUES(prev_node_code),
    next_node_code = VALUES(next_node_code),
    status = 1,
    deleted = 0;

-- ============================================================
-- 四、模块权限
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
    ('page.internship.log', '实习日志页面', 'PAGE', '/internship/logs', NULL, NULL, 63, 1, 0),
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
    'page.internship.log',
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

UPDATE sys_permission child
JOIN sys_permission parent
    ON parent.permission_code = 'page.internship.log'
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
        'page.internship.log',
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
        'page.internship.log',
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
        'page.internship.log',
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
        'page.internship.log',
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

COMMIT;
