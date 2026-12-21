-- =============================================================
-- 32-log-audit-menu.sql
-- 用途：1) 把日志相关页面从「用户与权限」「首页」下移出，集中到独立的「日志审计」一级菜单
--       2) 菜单结构归一化：简历改名「智能简历」并调整一级菜单排序（只调 sort_no，不改父子层级）
-- 背景：27/31 号脚本把「操作日志」「安全日志」挂在 menu.auth 下，
--       把「我的操作记录」挂在 menu.home 下，导致：
--         1) 日志（审计能力）与权限配置语义混在一起；
--         2) 首页因多了一个子项，在侧边栏被渲染成可展开分组。
-- 前置：01 → 31 已执行
-- 说明：可重复执行；执行后需重新登录前端，菜单才会刷新
-- 注意：本脚本必须在 27、31 之后执行（编号 32 已保证顺序）
-- =============================================================

USE ai_student_job_agent;

-- 1. 新增一级菜单：日志审计（放在「就业数据」之后、「AI 面试」之前）
INSERT INTO sys_permission
    (permission_code, permission_name, permission_type, resource_path, parent_id, sort_no, status)
VALUES ('menu.audit', '日志审计', 'MENU', '/audit', NULL, 45, 1)
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name),
                        resource_path   = VALUES(resource_path),
                        parent_id       = NULL,
                        sort_no         = VALUES(sort_no),
                        status          = 1;

-- 2. 三个日志页面统一挂到「日志审计」下
UPDATE sys_permission
SET parent_id = (
    SELECT id FROM (
        SELECT id FROM sys_permission WHERE permission_code = 'menu.audit'
    ) t
)
WHERE permission_code IN (
    'page.system.operation-log',
    'page.auth.log',
    'page.my.operation-log'
);

-- 3. 菜单授权给四个角色（父级菜单未授权时，侧边栏不会显示该分组）
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.permission_code = 'menu.audit'
WHERE r.role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
ON DUPLICATE KEY UPDATE permission_id = VALUES(permission_id);

-- 4. 校验：应看到三个日志页面的父级都是「日志审计」
SELECT p.permission_code,
       p.permission_name,
       p.parent_id,
       par.permission_name AS parent_name,
       p.sort_no
FROM sys_permission p
LEFT JOIN sys_permission par ON par.id = p.parent_id
WHERE p.permission_code IN (
    'menu.audit',
    'page.auth.log',
    'page.system.operation-log',
    'page.my.operation-log'
)
ORDER BY p.sort_no;

-- =============================================================
-- 5. 菜单结构归一化：改名 + 导航顺序调整（只调 sort_no，不改父子层级）
--    目标顺序：首页 → 检索页 → 通知中心 → 用户与权限 → 智能简历
--              → 岗位与申请 → 就业政策 → 就业数据 → 实习管理 → 日志审计 → AI 面试
-- =============================================================

-- 5.1 「我的简历」统一改名为「智能简历」（菜单与页面两处）
UPDATE sys_permission SET permission_name = '智能简历' WHERE permission_code = 'menu.resume';
UPDATE sys_permission SET permission_name = '智能简历' WHERE permission_code = 'page.resume.list';

-- 5.2 一级菜单排序（10 首页 / 11 检索页 / 12 通知中心 / 20 用户与权限 /
--                  21 智能简历 / 22 岗位与申请 / 30 就业政策 / 31 就业数据 /
--                  32 实习管理 / 45 日志审计 / 50 AI 面试）
UPDATE sys_permission SET sort_no = 11 WHERE permission_code = 'menu.search';
UPDATE sys_permission SET sort_no = 12 WHERE permission_code = 'menu.notification';
UPDATE sys_permission SET sort_no = 21 WHERE permission_code = 'menu.resume';
UPDATE sys_permission SET sort_no = 22 WHERE permission_code = 'menu.job';
UPDATE sys_permission SET sort_no = 31 WHERE permission_code = 'menu.dashboard';
UPDATE sys_permission SET sort_no = 32 WHERE permission_code = 'menu.internship';

-- 5.3 页面权限显示名去掉冗余的「页面」后缀（数据字典管理、首页等不含该后缀的不受影响）
UPDATE sys_permission
SET permission_name = REPLACE(permission_name, '页面', '')
WHERE permission_type = 'PAGE' AND permission_name LIKE '%页面%';

-- 5.4 分组名去掉冗余的「菜单」后缀
UPDATE sys_permission SET permission_name = '实习管理' WHERE permission_code = 'menu.internship';

-- 5.5 校验：查看一级菜单最终顺序
SELECT p.permission_code, p.permission_name, p.sort_no
FROM sys_permission p
WHERE p.permission_type = 'MENU' AND p.parent_id IS NULL AND p.status = 1
ORDER BY p.sort_no, p.id;

-- 5.6 校验：查看所有页面显示名
SELECT p.permission_code, p.permission_name, p.resource_path
FROM sys_permission p
WHERE p.permission_type = 'PAGE' AND p.status = 1
ORDER BY p.parent_id, p.sort_no, p.id;
