USE ai_student_job_agent;

-- 岗位申请关联简历版本（成员3 增量脚本）
-- 适用场景：已经执行过 08-job-matching.sql 的库，补充 job_application.resume_version_no。
-- 执行前提：已执行 15-resume.sql（简历模块）与 08-job-matching.sql。
-- 说明：
-- 1. 只修改岗位模块自己的表 job_application，不触碰 resume / resume_version 等他人模块的表。
-- 2. 契约中的 resume_version_id 尚未由组长统一迁移（17-cross-module-relations.sql 暂不存在），
--    因此这里先固定“简历ID + 版本号”，语义等价：版本号在一条简历内唯一。
-- 3. 脚本可重复执行：列已存在时跳过。

SET @column_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'job_application'
      AND COLUMN_NAME = 'resume_version_no'
);

SET @ddl := IF(
    @column_exists = 0,
    'ALTER TABLE job_application ADD COLUMN resume_version_no INT NULL COMMENT ''投递时固定的简历版本号，逻辑关联 resume_version.version_no'' AFTER resume_id',
    'SELECT 1'
);

PREPARE statement FROM @ddl;
EXECUTE statement;
DEALLOCATE PREPARE statement;
