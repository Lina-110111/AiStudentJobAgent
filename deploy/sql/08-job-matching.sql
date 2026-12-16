USE ai_student_job_agent;

-- 岗位匹配与申请模块（成员3）数据库脚本
-- 执行前提：已按顺序执行 01 至 07 号脚本。
-- 说明：
-- 1. 本脚本只新增岗位模块自己的业务表，不修改任何公共表结构。
-- 2. job_application 记录投递时使用的简历 resume_id 与其版本 resume_version_id；
--    job_match_record 记录匹配时使用的版本 resume_version_id。
--    两个版本字段都由接口层按简历契约（resolveForCurrentStudent）校验后写入，历史数据允许为空。
-- 3. 关联关系采用逻辑外键，与项目现有约定保持一致。

CREATE TABLE IF NOT EXISTS job_post (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    company_id BIGINT NOT NULL COMMENT '企业ID，逻辑关联 company.id',
    publisher_id BIGINT NOT NULL COMMENT '发布人用户ID，逻辑关联 sys_user.id',
    job_name VARCHAR(150) NOT NULL COMMENT '岗位名称',
    job_type VARCHAR(50) NULL COMMENT '岗位类型',
    city VARCHAR(50) NULL COMMENT '工作城市',
    education_requirement VARCHAR(50) NULL COMMENT '学历要求',
    salary_min DECIMAL(10, 2) NULL COMMENT '薪资下限（元/月）',
    salary_max DECIMAL(10, 2) NULL COMMENT '薪资上限（元/月）',
    job_description TEXT NULL COMMENT '岗位描述',
    requirements TEXT NULL COMMENT '任职要求',
    deadline DATETIME NULL COMMENT '申请截止时间',
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/CLOSED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_job_company (company_id),
    KEY idx_job_status (status),
    KEY idx_job_deadline (deadline),
    KEY idx_job_publisher (publisher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='招聘岗位表';

CREATE TABLE IF NOT EXISTS job_application (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    job_id BIGINT NOT NULL COMMENT '岗位ID，逻辑关联 job_post.id',
    student_id BIGINT NOT NULL COMMENT '学生用户ID，逻辑关联 sys_user.id',
    resume_id BIGINT NULL COMMENT '投递简历ID，逻辑关联 resume.id',
    resume_version_id BIGINT NULL COMMENT '投递时固定的简历版本ID，逻辑关联 resume_version.id',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/REVIEWING/INTERVIEW/OFFERED/REJECTED/WITHDRAWN',
    applied_at DATETIME NOT NULL COMMENT '申请时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job_student (job_id, student_id),
    KEY idx_application_student (student_id, status),
    KEY idx_application_job (job_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位申请表';

CREATE TABLE IF NOT EXISTS job_match_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id BIGINT NOT NULL COMMENT '学生用户ID，逻辑关联 sys_user.id',
    job_id BIGINT NOT NULL COMMENT '岗位ID，逻辑关联 job_post.id',
    resume_version_id BIGINT NULL COMMENT '匹配时使用的简历版本ID，逻辑关联 resume_version.id',
    match_score DECIMAL(5, 2) NOT NULL COMMENT '匹配分数，0-100',
    match_reason TEXT NULL COMMENT '匹配理由',
    improvement_suggestion TEXT NULL COMMENT '改进建议',
    source_type VARCHAR(16) NOT NULL COMMENT 'AI/RULE/HYBRID',
    model_name VARCHAR(100) NULL COMMENT '模型或规则名称',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_match_student_job (student_id, job_id),
    KEY idx_match_job (job_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位匹配记录表';

-- 演示岗位数据：仅在存在演示企业和至少一个用户时插入，避免影响其他环境。
INSERT INTO job_post (
    company_id, publisher_id, job_name, job_type, city, education_requirement,
    salary_min, salary_max, job_description, requirements, deadline, status
)
SELECT
    company_row.id,
    COALESCE(
        (SELECT user_row.id FROM sys_user user_row
         JOIN sys_user_role relation_row ON relation_row.user_id = user_row.id
         JOIN sys_role role_row ON role_row.id = relation_row.role_id
             AND role_row.role_code = 'HR' AND role_row.deleted = 0
         WHERE user_row.deleted = 0 ORDER BY user_row.id LIMIT 1),
        (SELECT fallback_row.id FROM sys_user fallback_row
         WHERE fallback_row.deleted = 0 ORDER BY fallback_row.id LIMIT 1)
    ),
    'Java 后端开发实习生',
    '实习',
    '杭州',
    '本科',
    4000.00,
    6000.00,
    '参与校园就业服务平台的接口开发、联调与单元测试，配合团队完成模块交付。',
    '熟悉 Java 基础与 Spring Boot，了解 MySQL 与 Git，具备良好的沟通与文档习惯。',
    DATE_ADD(NOW(), INTERVAL 30 DAY),
    'PUBLISHED'
FROM company company_row
WHERE company_row.company_code = 'DEMO_COMPANY'
  AND company_row.deleted = 0
  AND EXISTS (SELECT 1 FROM sys_user user_row WHERE user_row.deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM job_post job_row WHERE job_row.job_name = 'Java 后端开发实习生' AND job_row.deleted = 0);

INSERT INTO job_post (
    company_id, publisher_id, job_name, job_type, city, education_requirement,
    salary_min, salary_max, job_description, requirements, deadline, status
)
SELECT
    company_row.id,
    COALESCE(
        (SELECT user_row.id FROM sys_user user_row
         JOIN sys_user_role relation_row ON relation_row.user_id = user_row.id
         JOIN sys_role role_row ON role_row.id = relation_row.role_id
             AND role_row.role_code = 'HR' AND role_row.deleted = 0
         WHERE user_row.deleted = 0 ORDER BY user_row.id LIMIT 1),
        (SELECT fallback_row.id FROM sys_user fallback_row
         WHERE fallback_row.deleted = 0 ORDER BY fallback_row.id LIMIT 1)
    ),
    '前端开发实习生（Vue）',
    '实习',
    '杭州',
    '本科',
    4000.00,
    7000.00,
    '负责就业服务平台的前端页面与公共组件开发，参与接口联调和体验优化。',
    '熟悉 Vue 3、TypeScript、Element Plus，了解 Axios 与 ECharts，有组件化开发经验优先。',
    DATE_ADD(NOW(), INTERVAL 45 DAY),
    'PUBLISHED'
FROM company company_row
WHERE company_row.company_code = 'DEMO_COMPANY'
  AND company_row.deleted = 0
  AND EXISTS (SELECT 1 FROM sys_user user_row WHERE user_row.deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM job_post job_row WHERE job_row.job_name = '前端开发实习生（Vue）' AND job_row.deleted = 0);

INSERT INTO job_post (
    company_id, publisher_id, job_name, job_type, city, education_requirement,
    salary_min, salary_max, job_description, requirements, deadline, status
)
SELECT
    company_row.id,
    COALESCE(
        (SELECT user_row.id FROM sys_user user_row
         JOIN sys_user_role relation_row ON relation_row.user_id = user_row.id
         JOIN sys_role role_row ON role_row.id = relation_row.role_id
             AND role_row.role_code = 'HR' AND role_row.deleted = 0
         WHERE user_row.deleted = 0 ORDER BY user_row.id LIMIT 1),
        (SELECT fallback_row.id FROM sys_user fallback_row
         WHERE fallback_row.deleted = 0 ORDER BY fallback_row.id LIMIT 1)
    ),
    '数据分析实习生',
    '实习',
    '上海',
    '硕士',
    5000.00,
    8000.00,
    '负责就业数据统计口径梳理、指标计算和可视化分析报告的编写。',
    '熟悉 SQL 与 Python，了解统计分析基础，具备良好的逻辑思维与表达能力。',
    DATE_ADD(NOW(), INTERVAL 60 DAY),
    'PUBLISHED'
FROM company company_row
WHERE company_row.company_code = 'DEMO_COMPANY'
  AND company_row.deleted = 0
  AND EXISTS (SELECT 1 FROM sys_user user_row WHERE user_row.deleted = 0)
  AND NOT EXISTS (SELECT 1 FROM job_post job_row WHERE job_row.job_name = '数据分析实习生' AND job_row.deleted = 0);
