-- ============================================================
-- 17-demo-accounts.sql
-- 用途：创建四类角色的演示账号（仅限本地开发与课堂演示环境）
-- 演示口令：DEMO ONLY，禁止用于任何真实环境。
--           仓库内不保存明文口令，由部署方通过 DEMO_PASSWORD 环境变量统一设定；
--           本文件只写入对应的 BCrypt 哈希（cost=10，由本工程 Spring Security 生成）。
-- 执行方式：DBeaver 中打开本文件，选中连接 ai_student_job_agent，
--           按 Alt+X（执行 SQL 脚本），不要只选中部分语句执行。
-- 注意：本脚本可重复执行，已存在的账号会被重置密码并绑定正确角色。
-- ============================================================

USE ai_student_job_agent;

-- 1) 四类角色演示账号
--    email 留空，避免 uk_sys_user_email 唯一键冲突
INSERT INTO sys_user (username, password_hash, real_name, phone, email, status, deleted)
VALUES
    ('student_demo',   '$2a$10$vJ1OBMMjcWjv78xlpcSCT.S.tSJRDJ6IA5jL0ERQi1kR/559N/5Jy', '演示学生',     NULL, NULL, 1, 0),
    ('counselor_demo', '$2a$10$vJ1OBMMjcWjv78xlpcSCT.S.tSJRDJ6IA5jL0ERQi1kR/559N/5Jy', '演示辅导员',   NULL, NULL, 1, 0),
    ('hr_demo',        '$2a$10$vJ1OBMMjcWjv78xlpcSCT.S.tSJRDJ6IA5jL0ERQi1kR/559N/5Jy', '演示企业HR',   NULL, NULL, 1, 0),
    ('admin_demo',     '$2a$10$vJ1OBMMjcWjv78xlpcSCT.S.tSJRDJ6IA5jL0ERQi1kR/559N/5Jy', '演示院系管理员', NULL, NULL, 1, 0)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    real_name     = VALUES(real_name),
    status        = 1,
    deleted       = 0;

-- 2) 绑定角色（先清理旧绑定，保证一个演示账号只对应一个角色）
DELETE ur
FROM sys_user_role ur
         JOIN sys_user u ON u.id = ur.user_id
WHERE u.username IN ('student_demo', 'counselor_demo', 'hr_demo', 'admin_demo');

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM sys_user u
         JOIN sys_role r
              ON r.role_code = CASE u.username
                                   WHEN 'student_demo' THEN 'STUDENT'
                                   WHEN 'counselor_demo' THEN 'COUNSELOR'
                                   WHEN 'hr_demo' THEN 'HR'
                                   WHEN 'admin_demo' THEN 'COLLEGE_ADMIN'
                  END
WHERE u.username IN ('student_demo', 'counselor_demo', 'hr_demo', 'admin_demo')
  AND r.status = 1
  AND r.deleted = 0;

-- 3) 校验结果
SELECT u.id, u.username, u.real_name, u.status AS user_status, r.role_code
FROM sys_user u
         JOIN sys_user_role ur ON ur.user_id = u.id
         JOIN sys_role r ON r.id = ur.role_id
WHERE u.username IN ('student_demo', 'counselor_demo', 'hr_demo', 'admin_demo')
ORDER BY u.id;
