USE ai_student_job_agent;
SET @db := DATABASE();

-- 1) 投递时固定的简历版本
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE job_application ADD COLUMN resume_version_id BIGINT NULL COMMENT ''投递时固定的简历版本ID，逻辑关联 resume_version.id'' AFTER resume_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'job_application' AND COLUMN_NAME = 'resume_version_id'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 2) 匹配时使用的简历版本
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE job_match_record ADD COLUMN resume_version_id BIGINT NULL COMMENT ''匹配时使用的简历版本ID，逻辑关联 resume_version.id'' AFTER job_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'job_match_record' AND COLUMN_NAME = 'resume_version_id'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 3) 校验：两列都应查得到
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db
  AND TABLE_NAME IN ('job_application','job_match_record')
  AND COLUMN_NAME = 'resume_version_id';
