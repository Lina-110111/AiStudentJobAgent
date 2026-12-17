USE ai_student_job_agent;

SET @db := DATABASE();

-- AI 面试场次可选关联岗位；position 继续保存岗位名称快照。
-- 仅使用逻辑关联，不添加物理外键，不新增 application_id。
-- 可重复执行：字段或索引已存在时跳过对应 ALTER TABLE。
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE interview_session ADD COLUMN job_id BIGINT NULL COMMENT ''可选目标岗位ID，逻辑关联 job_post.id'' AFTER user_id',
        'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'interview_session' AND COLUMN_NAME = 'job_id'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE interview_session ADD INDEX idx_interview_job_user (job_id, user_id, created_at)',
        'SELECT 1')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'interview_session' AND INDEX_NAME = 'idx_interview_job_user'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'interview_session' AND COLUMN_NAME = 'job_id';

SELECT INDEX_NAME, SEQ_IN_INDEX, COLUMN_NAME
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'interview_session' AND INDEX_NAME = 'idx_interview_job_user'
ORDER BY SEQ_IN_INDEX;
