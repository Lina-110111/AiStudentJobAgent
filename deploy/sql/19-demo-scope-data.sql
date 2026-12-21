-- 演示账号数据范围补充脚本（成员6，第二阶段联调）。
-- 执行前提：已执行 17-demo-accounts.sql。
-- 17 号脚本只创建账号与角色，本脚本补充登录校验和数据范围演示所需的关联数据：
--   1. 演示账号邮箱标记为已验证（学生账号登录要求邮箱已验证）
--   2. 学生档案（成员6 学生个人统计）
--   3. 辅导员带班关系（COUNSELOR 数据范围）
--   4. HR 企业归属
--   5. 院系管理员院系范围（COLLEGE_ADMIN 数据范围）
-- 本脚本只写演示数据，不修改表结构，可重复执行。

USE ai_student_job_agent;

START TRANSACTION;

UPDATE sys_user
SET email_verified_at = COALESCE(email_verified_at, NOW())
WHERE username IN ('student_demo', 'counselor_demo', 'hr_demo', 'admin_demo')
  AND deleted = 0;

INSERT INTO student_profile (
    user_id,
    student_no,
    class_id,
    education,
    graduation_year,
    deleted
)
SELECT user_row.id, 'DEMO2026001', 1, '本科', 2026, 0
FROM sys_user user_row
WHERE user_row.username = 'student_demo'
  AND user_row.deleted = 0
ON DUPLICATE KEY UPDATE
    class_id = VALUES(class_id),
    deleted = 0;

INSERT INTO org_counselor_class (counselor_id, class_id, status, deleted)
SELECT user_row.id, 1, 1, 0
FROM sys_user user_row
WHERE user_row.username = 'counselor_demo'
  AND user_row.deleted = 0
ON DUPLICATE KEY UPDATE
    status = 1,
    deleted = 0;

INSERT INTO company_user (company_id, user_id, position_name, status, deleted)
SELECT 1, user_row.id, '招聘专员', 1, 0
FROM sys_user user_row
WHERE user_row.username = 'hr_demo'
  AND user_row.deleted = 0
ON DUPLICATE KEY UPDATE
    status = 1,
    deleted = 0;

INSERT INTO sys_user_college_scope (user_id, college_id)
SELECT user_row.id, 1
FROM sys_user user_row
WHERE user_row.username = 'admin_demo'
  AND user_row.deleted = 0
ON DUPLICATE KEY UPDATE
    college_id = VALUES(college_id);

COMMIT;
