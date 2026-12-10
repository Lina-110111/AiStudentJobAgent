USE ai_student_job_agent;

-- 执行前提：
-- 1. 已按顺序执行 01-create-database.sql、02-create-tables.sql、03-init-basic-data.sql。
-- 2. 已确认 sys_user 的 email 字段不存在重复的非空值。
-- 3. 执行前建议先运行以下只读检查：
--    SELECT VERSION();
--    SELECT email, COUNT(*) FROM sys_user
--    WHERE email IS NOT NULL AND deleted = 0
--    GROUP BY email HAVING COUNT(*) > 1;

-- 与现有核心表保持一致，业务关联采用逻辑外键并建立索引，不新增物理外键。
-- MySQL 8 不支持稳定的 ADD COLUMN IF NOT EXISTS 语法，因此通过存储过程检查元数据，
-- 保证脚本在重复执行时不会重复新增字段或索引。

DROP PROCEDURE IF EXISTS ensure_auth_column;
DROP PROCEDURE IF EXISTS ensure_auth_email_unique_index;
DROP PROCEDURE IF EXISTS assert_auth_required_roles;

DELIMITER $$

CREATE PROCEDURE ensure_auth_column(
    IN p_table_name VARCHAR(64),
    IN p_column_name VARCHAR(64),
    IN p_column_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table_name
          AND column_name = p_column_name
    ) THEN
        SET @ddl = CONCAT(
            'ALTER TABLE `', p_table_name, '` ADD COLUMN `',
            p_column_name, '` ', p_column_definition
        );
        PREPARE statement_to_run FROM @ddl;
        EXECUTE statement_to_run;
        DEALLOCATE PREPARE statement_to_run;
    END IF;
END$$

CREATE PROCEDURE ensure_auth_email_unique_index()
BEGIN
    DECLARE duplicate_count INT DEFAULT 0;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'sys_user'
          AND column_name = 'email'
          AND non_unique = 0
    ) THEN
        SELECT COUNT(*) INTO duplicate_count
        FROM (
            SELECT email
            FROM sys_user
            WHERE email IS NOT NULL AND deleted = 0
            GROUP BY email
            HAVING COUNT(*) > 1
        ) duplicate_emails;

        IF duplicate_count > 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'sys_user.email 存在重复值，请先人工处理后再执行 04-auth-rbac.sql';
        END IF;

        ALTER TABLE sys_user
            ADD UNIQUE KEY uk_sys_user_email (email);
    END IF;
END$$

CREATE PROCEDURE assert_auth_required_roles()
BEGIN
    DECLARE role_count INT DEFAULT 0;

    SELECT COUNT(*) INTO role_count
    FROM sys_role
    WHERE role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
      AND status = 1
      AND deleted = 0;

    IF role_count <> 4 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = '四个固定角色不完整，请先执行 03-init-basic-data.sql';
    END IF;
END$$

DELIMITER ;

-- sys_user 安全字段扩展。
CALL ensure_auth_column(
    'sys_user',
    'password_updated_at',
    'DATETIME NULL COMMENT ''最近密码更新时间'' AFTER `password_hash`'
);
CALL ensure_auth_column(
    'sys_user',
    'email_verified_at',
    'DATETIME NULL COMMENT ''邮箱验证时间'' AFTER `email`'
);
CALL ensure_auth_column(
    'sys_user',
    'must_change_password',
    'TINYINT NOT NULL DEFAULT 0 COMMENT ''下次登录必须修改密码：1是 0否'' AFTER `status`'
);
CALL ensure_auth_email_unique_index();

-- 权限类型增加 PAGE。
ALTER TABLE sys_permission
    MODIFY COLUMN permission_type VARCHAR(30) NOT NULL
        COMMENT 'MENU/PAGE/BUTTON/API/DATA';

CREATE TABLE IF NOT EXISTS student_profile (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户ID，逻辑关联 sys_user.id',
    student_no VARCHAR(50) NOT NULL COMMENT '学号',
    class_id BIGINT NOT NULL COMMENT '班级ID，逻辑关联 org_class.id',
    education VARCHAR(50) NULL COMMENT '学历',
    graduation_year SMALLINT NULL COMMENT '毕业年份',
    skills TEXT NULL COMMENT '技能说明',
    job_intention TEXT NULL COMMENT '求职意向',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_profile_user (user_id),
    UNIQUE KEY uk_student_profile_no (student_no),
    KEY idx_student_profile_class (class_id),
    KEY idx_student_profile_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='学生档案表';

CREATE TABLE IF NOT EXISTS auth_captcha_challenge (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    challenge_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '公开挑战ID',
    challenge_type VARCHAR(20) NOT NULL COMMENT 'MATH/SEQUENCE',
    scene VARCHAR(30) NOT NULL COMMENT 'LOGIN/REGISTER/EMAIL_CODE/PASSWORD_RESET',
    answer_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '答案HMAC-SHA256',
    attempt_count TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已尝试次数',
    max_attempts TINYINT UNSIGNED NOT NULL DEFAULT 5 COMMENT '最大尝试次数',
    requester_ip_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '请求IP哈希',
    expires_at DATETIME(3) NOT NULL COMMENT '过期时间',
    consumed_at DATETIME(3) NULL COMMENT '消费时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_captcha_challenge_id (challenge_id),
    KEY idx_auth_captcha_expires (expires_at),
    KEY idx_auth_captcha_scene_created (scene, created_at),
    CONSTRAINT chk_auth_captcha_type
        CHECK (challenge_type IN ('MATH', 'SEQUENCE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='认证验证码挑战表';

CREATE TABLE IF NOT EXISTS auth_email_code (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    email_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '规范化邮箱HMAC',
    user_id BIGINT NULL COMMENT '关联用户ID，注册前可为空',
    purpose VARCHAR(30) NOT NULL COMMENT 'REGISTER/PASSWORD_RESET/ACCOUNT_ACTIVATION',
    code_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '验证码HMAC-SHA256',
    attempt_count TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已尝试次数',
    max_attempts TINYINT UNSIGNED NOT NULL DEFAULT 5 COMMENT '最大尝试次数',
    requester_ip_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '请求IP哈希',
    sent_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发送时间',
    expires_at DATETIME(3) NOT NULL COMMENT '过期时间',
    consumed_at DATETIME(3) NULL COMMENT '消费时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_auth_email_code_lookup (email_hash, purpose, sent_at),
    KEY idx_auth_email_code_user (user_id, purpose),
    KEY idx_auth_email_code_expires (expires_at),
    CONSTRAINT chk_auth_email_code_purpose
        CHECK (purpose IN ('REGISTER', 'PASSWORD_RESET', 'ACCOUNT_ACTIVATION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='邮箱验证码表';

CREATE TABLE IF NOT EXISTS auth_login_limit (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    subject_type VARCHAR(20) NOT NULL COMMENT 'USERNAME/IP',
    subject_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '账号或IP的HMAC',
    failure_count INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当前窗口失败次数',
    window_started_at DATETIME(3) NOT NULL COMMENT '统计窗口开始时间',
    last_failed_at DATETIME(3) NOT NULL COMMENT '最近失败时间',
    locked_until DATETIME(3) NULL COMMENT '锁定截止时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_login_limit_subject (subject_type, subject_hash),
    KEY idx_auth_login_limit_locked (locked_until),
    CONSTRAINT chk_auth_login_limit_subject
        CHECK (subject_type IN ('USERNAME', 'IP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='登录失败限制表';

CREATE TABLE IF NOT EXISTS auth_login_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NULL COMMENT '识别出的用户ID',
    account_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '登录账号或邮箱HMAC',
    result VARCHAR(20) NOT NULL COMMENT 'SUCCESS/FAILURE',
    failure_reason VARCHAR(50) NULL COMMENT '失败原因编码',
    ip_address VARCHAR(45) NULL COMMENT '客户端IP',
    user_agent VARCHAR(500) NULL COMMENT 'User-Agent',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_auth_login_log_user_time (user_id, created_at),
    KEY idx_auth_login_log_account_time (account_hash, created_at),
    KEY idx_auth_login_log_result_time (result, created_at),
    CONSTRAINT chk_auth_login_log_result
        CHECK (result IN ('SUCCESS', 'FAILURE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='登录安全日志表';

CREATE TABLE IF NOT EXISTS auth_token_session (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    jti_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'JWT ID哈希',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    issued_at DATETIME(3) NOT NULL COMMENT '签发时间',
    expires_at DATETIME(3) NOT NULL COMMENT '过期时间',
    revoked_at DATETIME(3) NULL COMMENT '吊销时间',
    revoke_reason VARCHAR(100) NULL COMMENT '吊销原因',
    client_ip VARCHAR(45) NULL COMMENT '签发客户端IP',
    user_agent VARCHAR(500) NULL COMMENT '签发User-Agent',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_auth_token_session_jti (jti_hash),
    KEY idx_auth_token_session_user (user_id, revoked_at),
    KEY idx_auth_token_session_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='JWT服务端会话表';

CREATE TABLE IF NOT EXISTS auth_operation_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    operator_user_id BIGINT NOT NULL COMMENT '操作人用户ID',
    operation_type VARCHAR(50) NOT NULL COMMENT '操作类型',
    target_type VARCHAR(50) NOT NULL COMMENT '目标资源类型',
    target_id BIGINT NULL COMMENT '目标资源ID',
    detail_json JSON NULL COMMENT '脱敏后的变更摘要',
    ip_address VARCHAR(45) NULL COMMENT '客户端IP',
    user_agent VARCHAR(500) NULL COMMENT 'User-Agent',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_auth_operation_operator_time (operator_user_id, created_at),
    KEY idx_auth_operation_target (target_type, target_id),
    KEY idx_auth_operation_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='授权与账号管理操作日志表';

START TRANSACTION;

CALL assert_auth_required_roles();

-- 权限种子数据。ON DUPLICATE KEY UPDATE 保证重复执行不会产生重复权限。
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
    ('menu.home', '首页菜单', 'MENU', '/', NULL, NULL, 10, 1, 0),
    ('menu.auth', '用户与权限菜单', 'MENU', '/admin', NULL, NULL, 20, 1, 0),

    ('page.home', '首页', 'PAGE', '/', NULL, NULL, 10, 1, 0),
    ('page.user.profile', '个人档案页面', 'PAGE', '/profile', NULL, NULL, 20, 1, 0),
    ('page.user.management', '用户管理页面', 'PAGE', '/admin/users', NULL, NULL, 30, 1, 0),
    ('page.role.management', '角色管理页面', 'PAGE', '/admin/roles', NULL, NULL, 40, 1, 0),
    ('page.auth.log', '安全日志页面', 'PAGE', '/admin/auth-logs', NULL, NULL, 50, 1, 0),

    ('button.user.create', '创建用户', 'BUTTON', NULL, NULL, NULL, 10, 1, 0),
    ('button.user.status', '启停用户', 'BUTTON', NULL, NULL, NULL, 20, 1, 0),
    ('button.user.role', '分配用户角色', 'BUTTON', NULL, NULL, NULL, 30, 1, 0),
    ('button.user.data-scope', '设置用户数据范围', 'BUTTON', NULL, NULL, NULL, 40, 1, 0),
    ('button.role.permission', '保存角色权限', 'BUTTON', NULL, NULL, NULL, 50, 1, 0),

    ('api.user.profile.get', '查询本人档案', 'API', '/api/v1/users/profile', 'GET', NULL, 10, 1, 0),
    ('api.user.profile.update', '修改本人档案', 'API', '/api/v1/users/profile', 'PUT', NULL, 20, 1, 0),
    ('api.user.page', '分页查询用户', 'API', '/api/v1/users/page', 'GET', NULL, 30, 1, 0),
    ('api.user.detail', '查询用户详情', 'API', '/api/v1/users/{id}', 'GET', NULL, 40, 1, 0),
    ('api.user.create', '邀请创建用户', 'API', '/api/v1/users', 'POST', NULL, 50, 1, 0),
    ('api.user.status.update', '修改用户状态', 'API', '/api/v1/users/{id}/status', 'PUT', NULL, 60, 1, 0),
    ('api.user.role.assign', '分配用户角色', 'API', '/api/v1/users/{id}/roles', 'PUT', NULL, 70, 1, 0),
    ('api.user.data-scope.assign', '设置用户数据范围', 'API', '/api/v1/users/{id}/data-scope', 'PUT', NULL, 80, 1, 0),
    ('api.role.list', '查询角色列表', 'API', '/api/v1/roles', 'GET', NULL, 90, 1, 0),
    ('api.permission.tree', '查询权限树', 'API', '/api/v1/permissions/tree', 'GET', NULL, 100, 1, 0),
    ('api.role.permission.get', '查询角色权限', 'API', '/api/v1/roles/{roleCode}/permissions', 'GET', NULL, 110, 1, 0),
    ('api.role.permission.update', '更新角色权限', 'API', '/api/v1/roles/{roleCode}/permissions', 'PUT', NULL, 120, 1, 0),
    ('api.auth.login-log.page', '查询登录日志', 'API', '/api/v1/auth/logs/login', 'GET', NULL, 130, 1, 0),
    ('api.auth.operation-log.page', '查询授权操作日志', 'API', '/api/v1/auth/logs/operations', 'GET', NULL, 140, 1, 0),

    ('data.scope', '数据范围权限', 'DATA', NULL, NULL, NULL, 90, 1, 0),
    ('data.self', '本人数据', 'DATA', NULL, NULL, NULL, 10, 1, 0),
    ('data.counselor-class', '辅导员管理班级数据', 'DATA', NULL, NULL, NULL, 20, 1, 0),
    ('data.company', 'HR所属企业数据', 'DATA', NULL, NULL, NULL, 30, 1, 0),
    ('data.college', '管理员授权院系数据', 'DATA', NULL, NULL, NULL, 40, 1, 0)
ON DUPLICATE KEY UPDATE
    permission_name = VALUES(permission_name),
    permission_type = VALUES(permission_type),
    resource_path = VALUES(resource_path),
    http_method = VALUES(http_method),
    sort_no = VALUES(sort_no),
    status = 1,
    deleted = 0;

-- 修正权限父子关系；临时表避免多级 UPDATE 的歧义。
CREATE TEMPORARY TABLE auth_permission_parent_map (
    child_code VARCHAR(100) NOT NULL,
    parent_code VARCHAR(100) NOT NULL,
    PRIMARY KEY (child_code)
);

INSERT INTO auth_permission_parent_map (child_code, parent_code)
VALUES
    ('page.home', 'menu.home'),
    ('page.user.profile', 'menu.auth'),
    ('page.user.management', 'menu.auth'),
    ('page.role.management', 'menu.auth'),
    ('page.auth.log', 'menu.auth'),
    ('button.user.create', 'page.user.management'),
    ('button.user.status', 'page.user.management'),
    ('button.user.role', 'page.user.management'),
    ('button.user.data-scope', 'page.user.management'),
    ('button.role.permission', 'page.role.management'),
    ('api.user.profile.get', 'page.user.profile'),
    ('api.user.profile.update', 'page.user.profile'),
    ('api.user.page', 'page.user.management'),
    ('api.user.detail', 'page.user.management'),
    ('api.user.create', 'page.user.management'),
    ('api.user.status.update', 'page.user.management'),
    ('api.user.role.assign', 'page.user.management'),
    ('api.user.data-scope.assign', 'page.user.management'),
    ('api.role.list', 'page.role.management'),
    ('api.permission.tree', 'page.role.management'),
    ('api.role.permission.get', 'page.role.management'),
    ('api.role.permission.update', 'page.role.management'),
    ('api.auth.login-log.page', 'page.auth.log'),
    ('api.auth.operation-log.page', 'page.auth.log'),
    ('data.self', 'data.scope'),
    ('data.counselor-class', 'data.scope'),
    ('data.company', 'data.scope'),
    ('data.college', 'data.scope');

UPDATE sys_permission child
JOIN auth_permission_parent_map mapping
    ON mapping.child_code = child.permission_code
JOIN sys_permission parent
    ON parent.permission_code = mapping.parent_code
SET child.parent_id = parent.id;

DROP TEMPORARY TABLE auth_permission_parent_map;

-- STUDENT：首页、个人档案和本人数据范围。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.home',
        'page.home',
        'page.user.profile',
        'api.user.profile.get',
        'api.user.profile.update',
        'data.self'
    )
WHERE role_row.role_code = 'STUDENT'
  AND role_row.deleted = 0
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- COUNSELOR：个人档案、管理班级学生查询和班级数据范围；不授予账号变更权限。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.home',
        'menu.auth',
        'page.home',
        'page.user.profile',
        'page.user.management',
        'api.user.profile.get',
        'api.user.profile.update',
        'api.user.page',
        'api.user.detail',
        'data.self',
        'data.counselor-class'
    )
WHERE role_row.role_code = 'COUNSELOR'
  AND role_row.deleted = 0
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- HR：个人档案和所属企业数据范围。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.home',
        'page.home',
        'page.user.profile',
        'api.user.profile.get',
        'api.user.profile.update',
        'data.self',
        'data.company'
    )
WHERE role_row.role_code = 'HR'
  AND role_row.deleted = 0
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

-- COLLEGE_ADMIN：用户、角色和日志管理权限，以及授权院系数据范围。
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM sys_role role_row
JOIN sys_permission permission_row
    ON permission_row.permission_code IN (
        'menu.home',
        'menu.auth',
        'page.home',
        'page.user.profile',
        'page.user.management',
        'page.role.management',
        'page.auth.log',
        'button.user.create',
        'button.user.status',
        'button.user.role',
        'button.user.data-scope',
        'button.role.permission',
        'api.user.profile.get',
        'api.user.profile.update',
        'api.user.page',
        'api.user.detail',
        'api.user.create',
        'api.user.status.update',
        'api.user.role.assign',
        'api.user.data-scope.assign',
        'api.role.list',
        'api.permission.tree',
        'api.role.permission.get',
        'api.role.permission.update',
        'api.auth.login-log.page',
        'api.auth.operation-log.page',
        'data.self',
        'data.college'
    )
WHERE role_row.role_code = 'COLLEGE_ADMIN'
  AND role_row.deleted = 0
  AND permission_row.deleted = 0
ON DUPLICATE KEY UPDATE
    role_id = VALUES(role_id),
    permission_id = VALUES(permission_id);

COMMIT;

DROP PROCEDURE IF EXISTS ensure_auth_column;
DROP PROCEDURE IF EXISTS ensure_auth_email_unique_index;
DROP PROCEDURE IF EXISTS assert_auth_required_roles;
