-- ============================================================
-- 20-internship-company-job.sql
-- 用途：实习管理模块（成员4，第二阶段）为 internship_application 增加企业/岗位逻辑关联。
-- 执行前提：已执行 10-internship.sql；17/19 演示账号与数据范围脚本可选。
-- 说明：
--   1. company_id、job_id 均可空，兼容历史申请（旧数据仍保留 company_name/position_name 名称快照）。
--   2. 不新增物理外键：企业、岗位均为逻辑关联，与项目现有风格一致，避免逻辑删除与跨模块耦合。
--   3. 新增两个索引：HR 按企业+状态过滤申请、按岗位反查实习。
--   4. 本脚本可重复执行：列或索引已存在时自动跳过。
-- 注意：按组长要求，字段/索引变更需先确认后再在共享库执行；本地演示库已执行本脚本。
-- ============================================================

USE ai_student_job_agent;

-- 1) company_id（位于 student_id 之后）
SET @db := DATABASE();
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE internship_application ADD COLUMN company_id BIGINT NULL COMMENT ''实习企业ID，逻辑关联 company.id'' AFTER student_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'internship_application'
      AND COLUMN_NAME = 'company_id'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 2) job_id（位于 company_id 之后）
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE internship_application ADD COLUMN job_id BIGINT NULL COMMENT ''来源岗位ID，逻辑关联 job_post.id'' AFTER company_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'internship_application'
      AND COLUMN_NAME = 'job_id'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 3) 索引：企业 + 状态（HR 企业范围列表/待办）
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'CREATE INDEX idx_internship_company_status ON internship_application (company_id, status)',
        'SELECT 1')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'internship_application'
      AND INDEX_NAME = 'idx_internship_company_status'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 4) 索引：岗位反查
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'CREATE INDEX idx_internship_job ON internship_application (job_id)',
        'SELECT 1')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'internship_application'
      AND INDEX_NAME = 'idx_internship_job'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 5) 执行后核对
SHOW COLUMNS FROM internship_application LIKE 'company_id';
SHOW COLUMNS FROM internship_application LIKE 'job_id';
SHOW INDEX FROM internship_application WHERE Key_name IN ('idx_internship_company_status', 'idx_internship_job');
