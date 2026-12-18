USE ai_student_job_agent;

-- 管理员用户开通、邀请、动态菜单与运行时字典的增量结构。
-- 执行前提：已执行 01 至 22 号脚本。
-- 本脚本可重复执行，不修改已有角色编码和已有权限编码。

CREATE TABLE IF NOT EXISTS sys_user_invitation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '被邀请用户ID，逻辑关联 sys_user.id',
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '邀请令牌 HMAC-SHA256 摘要',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/USED/REVOKED',
    expires_at DATETIME NOT NULL COMMENT '过期时间',
    used_at DATETIME NULL COMMENT '接受时间',
    created_by BIGINT NOT NULL COMMENT '邀请创建人用户ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_invitation_token (token_hash),
    KEY idx_user_invitation_user_status (user_id, status, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='非学生用户邀请表';

CREATE TABLE IF NOT EXISTS sys_dict_type (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    dict_code VARCHAR(100) NOT NULL COMMENT '字典编码',
    dict_name VARCHAR(100) NOT NULL COMMENT '字典名称',
    description VARCHAR(255) NULL COMMENT '说明',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_type_code (dict_code),
    KEY idx_dict_type_status (status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='运行时字典类型表';

CREATE TABLE IF NOT EXISTS sys_dict_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    dict_code VARCHAR(100) NOT NULL COMMENT '逻辑关联 sys_dict_type.dict_code',
    item_value VARCHAR(100) NOT NULL COMMENT '字典值',
    item_label VARCHAR(100) NOT NULL COMMENT '显示文本',
    sort_no INT NOT NULL DEFAULT 0 COMMENT '排序',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    remark VARCHAR(255) NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_item_value (dict_code, item_value),
    KEY idx_dict_item_code_sort (dict_code, status, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='运行时字典项表';

START TRANSACTION;

INSERT INTO sys_permission (
    permission_code, permission_name, permission_type, resource_path, http_method,
    parent_id, sort_no, status, deleted
)
VALUES
    ('page.system.dictionary', '数据字典管理', 'PAGE', '/admin/dictionaries', NULL, NULL, 55, 1, 0),
    ('button.dict.create', '新增字典', 'BUTTON', NULL, NULL, NULL, 90, 1, 0),
    ('button.dict.update', '编辑字典', 'BUTTON', NULL, NULL, NULL, 91, 1, 0),
    ('button.dict.delete', '删除字典项', 'BUTTON', NULL, NULL, NULL, 92, 1, 0),
    ('api.user.invite', '邀请非学生用户', 'API', '/api/v1/users/invitations', 'POST', NULL, 185, 1, 0),
    ('api.dict.read', '读取运行时字典', 'API', '/api/v1/dictionaries/{dictCode}', 'GET', NULL, 500, 1, 0),
    ('api.dict.page', '分页查询字典类型', 'API', '/api/v1/dictionaries/page', 'GET', NULL, 501, 1, 0),
    ('api.dict.create', '新增字典类型', 'API', '/api/v1/dictionaries', 'POST', NULL, 502, 1, 0),
    ('api.dict.update', '编辑字典类型', 'API', '/api/v1/dictionaries/{dictCode}', 'PUT', NULL, 503, 1, 0),
    ('api.dict.status', '启停字典类型', 'API', '/api/v1/dictionaries/{dictCode}/status', 'PUT', NULL, 504, 1, 0),
    ('api.dict.items', '查询字典项', 'API', '/api/v1/dictionaries/{dictCode}/items', 'GET', NULL, 505, 1, 0),
    ('api.dict.item.create', '新增字典项', 'API', '/api/v1/dictionaries/{dictCode}/items', 'POST', NULL, 506, 1, 0),
    ('api.dict.item.update', '编辑字典项', 'API', '/api/v1/dictionary-items/{id}', 'PUT', NULL, 507, 1, 0),
    ('api.dict.item.delete', '删除字典项', 'API', '/api/v1/dictionary-items/{id}', 'DELETE', NULL, 508, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'menu.auth'
SET child.parent_id = parent.id
WHERE child.permission_code = 'page.system.dictionary';

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.user.management'
SET child.parent_id = parent.id
WHERE child.permission_code = 'api.user.invite';

UPDATE sys_permission child
JOIN sys_permission parent ON parent.permission_code = 'page.system.dictionary'
SET child.parent_id = parent.id
WHERE child.permission_code IN (
    'button.dict.create',
    'button.dict.update',
    'button.dict.delete',
    'api.dict.read',
    'api.dict.page',
    'api.dict.create',
    'api.dict.update',
    'api.dict.status',
    'api.dict.items',
    'api.dict.item.create',
    'api.dict.item.update',
    'api.dict.item.delete'
);

-- 运行时菜单直接展示数据库名称；统一已有菜单的展示文案，不修改权限编码。
UPDATE sys_permission SET permission_name = '首页' WHERE permission_code = 'menu.home';
UPDATE sys_permission SET permission_name = '用户与权限' WHERE permission_code = 'menu.auth';
UPDATE sys_permission SET permission_name = '岗位与申请' WHERE permission_code = 'menu.job';
UPDATE sys_permission SET permission_name = '智能简历' WHERE permission_code = 'menu.resume';
UPDATE sys_permission SET permission_name = '实习管理' WHERE permission_code = 'menu.internship';
UPDATE sys_permission SET permission_name = 'AI 面试' WHERE permission_code = 'menu.interview';
UPDATE sys_permission SET permission_name = '就业政策' WHERE permission_code = 'menu.policy';
UPDATE sys_permission SET permission_name = '就业数据' WHERE permission_code = 'menu.dashboard';

-- 所有角色可读取运行时字典；字典管理只授予系统唯一的管理角色 COLLEGE_ADMIN。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code = 'api.dict.read'
WHERE role_row.role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row ON permission_row.permission_code IN (
    'page.system.dictionary',
    'button.dict.create',
    'button.dict.update',
    'button.dict.delete',
    'api.user.invite',
    'api.dict.page',
    'api.dict.create',
    'api.dict.update',
    'api.dict.status',
    'api.dict.items',
    'api.dict.item.create',
    'api.dict.item.update',
    'api.dict.item.delete'
)
WHERE role_row.role_code = 'COLLEGE_ADMIN'
  AND role_row.status = 1
  AND role_row.deleted = 0
  AND permission_row.status = 1
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO sys_dict_type (dict_code, dict_name, description, status, deleted)
VALUES
    ('user_status', '用户状态', '用户账号启停状态', 1, 0),
    ('role_code', '固定角色', '系统四种固定角色', 1, 0),
    ('job_status', '岗位状态', '招聘岗位状态', 1, 0),
    ('application_status', '岗位申请状态', '学生岗位申请状态', 1, 0),
    ('internship_status', '实习申请状态', '实习申请与审批状态', 1, 0),
    ('resume_status', '简历状态', '简历草稿与可用状态', 1, 0),
    ('interview_scene', '面试场景', 'AI 面试训练场景', 1, 0),
    ('permission_type', '权限类型', '菜单、页面、按钮、接口与数据权限', 1, 0)
ON DUPLICATE KEY UPDATE
    dict_name = VALUES(dict_name),
    description = VALUES(description),
    status = 1,
    deleted = 0;

INSERT INTO sys_dict_item (
    dict_code, item_value, item_label, sort_no, status, remark, deleted
)
VALUES
    ('user_status', '1', '启用', 10, 1, NULL, 0),
    ('user_status', '0', '停用', 20, 1, NULL, 0),
    ('role_code', 'STUDENT', '学生', 10, 1, NULL, 0),
    ('role_code', 'COUNSELOR', '辅导员', 20, 1, NULL, 0),
    ('role_code', 'HR', '企业 HR', 30, 1, NULL, 0),
    ('role_code', 'COLLEGE_ADMIN', '院系管理员', 40, 1, NULL, 0),
    ('job_status', 'DRAFT', '草稿', 10, 1, NULL, 0),
    ('job_status', 'PUBLISHED', '已发布', 20, 1, NULL, 0),
    ('job_status', 'CLOSED', '已关闭', 30, 1, NULL, 0),
    ('application_status', 'PENDING', '待处理', 10, 1, NULL, 0),
    ('application_status', 'REVIEWING', '筛选中', 20, 1, NULL, 0),
    ('application_status', 'INTERVIEW', '面试中', 30, 1, NULL, 0),
    ('application_status', 'OFFERED', '已录用', 40, 1, NULL, 0),
    ('application_status', 'REJECTED', '未通过', 50, 1, NULL, 0),
    ('application_status', 'WITHDRAWN', '已撤回', 60, 1, NULL, 0),
    ('internship_status', 'IN_REVIEW', '审批中', 10, 1, NULL, 0),
    ('internship_status', 'RETURNED', '已退回', 20, 1, NULL, 0),
    ('internship_status', 'PASSED', '审批通过', 30, 1, NULL, 0),
    ('internship_status', 'REJECTED', '已驳回', 40, 1, NULL, 0),
    ('internship_status', 'COMPLETED', '已完成', 50, 1, NULL, 0),
    ('resume_status', 'DRAFT', '草稿', 10, 1, NULL, 0),
    ('resume_status', 'READY', '可用', 20, 1, NULL, 0),
    ('interview_scene', 'TECH', '技术岗', 10, 1, NULL, 0),
    ('interview_scene', 'MANAGEMENT', '管理岗', 20, 1, NULL, 0),
    ('interview_scene', 'COMPREHENSIVE', '综合素质', 30, 1, NULL, 0),
    ('permission_type', 'MENU', '菜单', 10, 1, NULL, 0),
    ('permission_type', 'PAGE', '页面', 20, 1, NULL, 0),
    ('permission_type', 'BUTTON', '按钮', 30, 1, NULL, 0),
    ('permission_type', 'API', '接口', 40, 1, NULL, 0),
    ('permission_type', 'DATA', '数据', 50, 1, NULL, 0)
ON DUPLICATE KEY UPDATE
    item_label = VALUES(item_label),
    sort_no = VALUES(sort_no),
    status = 1,
    remark = VALUES(remark),
    deleted = 0;

COMMIT;
