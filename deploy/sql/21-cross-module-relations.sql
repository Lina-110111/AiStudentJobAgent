-- ============================================================
-- 21-cross-module-relations.sql
-- 用途：第二阶段跨模块关系迁移（组长确认后由成员执行），为岗位匹配/投递固定简历版本。
-- 执行前提：已执行 08-job-matching.sql（job_application、job_match_record 存在）、
--           15-resume.sql（resume、resume_version 存在）。
-- 说明：
--   1. 只新增两个可空列，历史记录保持 NULL（旧数据没有版本信息，不伪造关联）。
--   2. 均为逻辑关联 resume_version.id，不建物理外键，与项目现有风格一致。
--   3. 不新增索引：这两列只用于详情回显与快照校验，没有按版本号检索的查询路径；
--      如后续出现"按版本查投递"的需求再单独补索引。
--   4. 本脚本可重复执行：列已存在时自动跳过。
-- ============================================================

USE ai_student_job_agent;

-- 1) job_application.resume_version_id：投递时固定使用的简历版本（位于 resume_id 之后）
SET @db := DATABASE();
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE job_application ADD COLUMN resume_version_id BIGINT NULL COMMENT ''投递时固定的简历版本ID，逻辑关联 resume_version.id'' AFTER resume_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'job_application'
      AND COLUMN_NAME = 'resume_version_id'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 2) job_match_record.resume_version_id：本次匹配使用的简历版本（位于 job_id 之后）
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE job_match_record ADD COLUMN resume_version_id BIGINT NULL COMMENT ''匹配时使用的简历版本ID，逻辑关联 resume_version.id'' AFTER job_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db
      AND TABLE_NAME = 'job_match_record'
      AND COLUMN_NAME = 'resume_version_id'
);
PREPARE s FROM @sql;
EXECUTE s;
DEALLOCATE PREPARE s;

-- 3) 校验结果：两列都应存在
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db
  AND TABLE_NAME IN ('job_application', 'job_match_record')
  AND COLUMN_NAME = 'resume_version_id'
ORDER BY TABLE_NAME;