USE ai_student_job_agent;

-- 智能简历模块（成员2）数据库脚本
-- 执行前提：已按顺序执行 01 至 14 号脚本。
-- 说明：
-- 1. 本脚本只新增简历模块自己的 4 张业务表，不修改任何公共表结构；
--    其中 resume_parse_record / resume_diagnosis 已在 docs/05 数据库设计说明中预留。
-- 2. 关联关系采用逻辑外键（user_id、resume_id），与项目现有约定保持一致。
-- 3. resume.file_url 保存相对于上传根目录的路径，不落库服务器绝对路径；
--    结构化内容与诊断明细使用 JSON 字符串存放，避免为大字段单独建表。

CREATE TABLE IF NOT EXISTS resume (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '学生用户ID，逻辑关联 sys_user.id',
    title VARCHAR(100) NOT NULL COMMENT '简历标题',
    file_name VARCHAR(200) NOT NULL COMMENT '原始文件名',
    file_url VARCHAR(255) NOT NULL COMMENT '文件相对存储路径',
    file_type VARCHAR(10) NOT NULL COMMENT 'PDF/DOC/DOCX/TXT',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT草稿/READY可用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_resume_user (user_id, deleted),
    KEY idx_resume_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生简历表';

CREATE TABLE IF NOT EXISTS resume_version (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    resume_id BIGINT NOT NULL COMMENT '简历ID，逻辑关联 resume.id',
    version_no INT NOT NULL COMMENT '版本号，从 1 开始递增',
    content_json LONGTEXT NOT NULL COMMENT '结构化内容 JSON 字符串（小驼峰字段）',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_resume_version (resume_id, version_no),
    KEY idx_version_resume (resume_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简历版本表';

CREATE TABLE IF NOT EXISTS resume_parse_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    resume_id BIGINT NOT NULL COMMENT '简历ID，逻辑关联 resume.id',
    raw_text LONGTEXT NULL COMMENT '提取到的简历原文',
    parsed_json LONGTEXT NULL COMMENT '解析结果 JSON 字符串',
    parse_status VARCHAR(20) NOT NULL COMMENT 'PENDING/PROCESSING/SUCCESS/FAILED',
    parser_name VARCHAR(100) NULL COMMENT '解析器名称，如 LOCAL_RULE_PARSER_V1',
    error_message VARCHAR(500) NULL COMMENT '失败原因',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_parse_resume (resume_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简历解析记录表';

CREATE TABLE IF NOT EXISTS resume_diagnosis (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    resume_id BIGINT NOT NULL COMMENT '简历ID，逻辑关联 resume.id',
    user_id BIGINT NOT NULL COMMENT '学生用户ID，逻辑关联 sys_user.id',
    target_position VARCHAR(100) NULL COMMENT '诊断时使用的目标岗位',
    score DECIMAL(5, 2) NOT NULL COMMENT '综合得分，0-100',
    report_json LONGTEXT NULL COMMENT '报告明细 JSON 字符串（优势/不足/建议/维度）',
    source_type VARCHAR(16) NOT NULL COMMENT 'AI/RULE/HYBRID',
    model_name VARCHAR(100) NULL COMMENT '模型或规则名称',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_diagnosis_resume (resume_id, id),
    KEY idx_diagnosis_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简历诊断记录表';