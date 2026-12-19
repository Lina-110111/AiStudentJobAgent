-- =====================================================================
-- 用户行为演示数据（成员6 · 第三阶段），编号 29。
-- 前提：27 已建表、08 已存在演示岗位（job_post 3 条）、17/19 已执行
--       （四个演示账号与学生档案/带班/院系范围）。
--
-- 说明：
--   1. 所有种子事件 is_demo=1，并使用固定 event_id（demo-*），可重复执行；
--      重跑只会先删除本脚本写入的演示事件，不触碰真实采集数据。
--   2. 用户ID一律按用户名查询（不写死 1/2/3），兼容全新容器中
--      自增ID顺序（17 号脚本的插入顺序为 student/counselor/hr/admin）。
--   3. 事件时间相对 NOW() 生成：约 24 小时均匀分布 + 最近 30 分钟加密分布，
--      使实时大屏首次打开即有趋势/热度/转化数据。
--   4. 种子事件是历史数据，不会经过 Kafka 消费者，因此本脚本在最后
--      按事件权重重算演示账号的 user_interest_feature（派生表，可重建）。
--   5. job_recommendation 的演示曝光用 batch_no LIKE 'demo-rec-%' 幂等清理。
-- =====================================================================

USE ai_student_job_agent;

SET @student_id   = (SELECT id FROM sys_user WHERE username = 'student_demo'   AND deleted = 0 LIMIT 1);
SET @counselor_id = (SELECT id FROM sys_user WHERE username = 'counselor_demo' AND deleted = 0 LIMIT 1);
SET @admin_id     = (SELECT id FROM sys_user WHERE username = 'admin_demo'     AND deleted = 0 LIMIT 1);

-- 演示岗位取当前库中前 3 个未删除岗位（08 号脚本的 3 条演示岗）。
SET @job1 = (SELECT id FROM job_post WHERE deleted = 0 ORDER BY id LIMIT 1);
SET @job2 = (SELECT id FROM job_post WHERE deleted = 0 ORDER BY id LIMIT 1 OFFSET 1);
SET @job3 = (SELECT id FROM job_post WHERE deleted = 0 ORDER BY id LIMIT 1 OFFSET 2);

-- 仅清理本脚本写入的演示事件（is_demo=1）与演示推荐曝光批次。
DELETE FROM user_behavior_event WHERE is_demo = 1;
DELETE FROM job_recommendation WHERE batch_no LIKE 'demo-rec-%';

-- ---------------------------------------------------------------------
-- 1. student_demo：最近 24 小时，约 360 条，每约 4 分钟一条
-- ---------------------------------------------------------------------
INSERT INTO user_behavior_event (
    event_id, user_id, event_type, target_type, target_id,
    keyword, city, job_type, source, session_id, event_time, is_demo, created_at
)
WITH RECURSIVE seq (n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 359
)
SELECT
    CONCAT('demo-stu-day-', LPAD(n, 4, '0')),
    @student_id,
    ELT(1 + MOD(n, 10),
        'VIEW_JOB', 'VIEW_JOB', 'VIEW_JOB', 'VIEW_JOB',
        'CLICK_JOB', 'CLICK_JOB',
        'SEARCH_JOB', 'SEARCH_JOB',
        'APPLY_JOB', 'PAGE_VIEW'),
    CASE WHEN MOD(n, 10) = 9 THEN 'PAGE' ELSE 'JOB' END,
    CASE WHEN MOD(n, 10) = 9 THEN 'job-square'
         ELSE CAST(ELT(1 + MOD(n, 3), @job1, @job2, @job3) AS CHAR) END,
    CASE WHEN MOD(n, 10) IN (6, 7)
         THEN ELT(1 + MOD(n, 6), 'Java', 'Vue', '数据分析', '实习', '前端', '测试')
         ELSE NULL END,
    job.city,
    job.job_type,
    CASE WHEN MOD(n, 10) IN (4, 5, 8) THEN 'RECOMMEND' ELSE 'PAGE' END,
    CONCAT('demo-session-', FLOOR(n / 18)),
    DATE_SUB(NOW(), INTERVAL (n * 4 + MOD(n, 3)) MINUTE),
    1,
    DATE_SUB(NOW(), INTERVAL (n * 4 + MOD(n, 3)) MINUTE)
FROM seq
JOIN job_post job
  ON job.id = ELT(1 + MOD(seq.n, 3), @job1, @job2, @job3)
WHERE @student_id IS NOT NULL
  AND @job1 IS NOT NULL;

-- ---------------------------------------------------------------------
-- 2. student_demo：最近 30 分钟内 90 条高频事件（实时趋势图更明显）
-- ---------------------------------------------------------------------
INSERT INTO user_behavior_event (
    event_id, user_id, event_type, target_type, target_id,
    keyword, city, job_type, source, session_id, event_time, is_demo, created_at
)
WITH RECURSIVE seq (n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 89
)
SELECT
    CONCAT('demo-stu-now-', LPAD(n, 3, '0')),
    @student_id,
    ELT(1 + MOD(n, 9),
        'VIEW_JOB', 'VIEW_JOB', 'CLICK_JOB', 'SEARCH_JOB',
        'VIEW_JOB', 'CLICK_JOB', 'APPLY_JOB', 'VIEW_JOB', 'PAGE_VIEW'),
    CASE WHEN MOD(n, 9) = 8 THEN 'PAGE' ELSE 'JOB' END,
    CASE WHEN MOD(n, 9) = 8 THEN 'job-square'
         ELSE CAST(ELT(1 + MOD(n, 3), @job1, @job2, @job3) AS CHAR) END,
    CASE WHEN MOD(n, 9) = 3
         THEN ELT(1 + MOD(n, 5), 'Java', 'Vue', '实习岗位', '杭州', '数据分析')
         ELSE NULL END,
    job.city,
    job.job_type,
    CASE WHEN MOD(n, 9) IN (2, 5, 6) THEN 'RECOMMEND' ELSE 'PAGE' END,
    CONCAT('demo-live-', FLOOR(n / 10)),
    DATE_SUB(NOW(), INTERVAL MOD(n, 30) MINUTE),
    1,
    DATE_SUB(NOW(), INTERVAL MOD(n, 30) MINUTE)
FROM seq
JOIN job_post job
  ON job.id = ELT(1 + MOD(seq.n, 3), @job1, @job2, @job3)
WHERE @student_id IS NOT NULL
  AND @job1 IS NOT NULL;

-- ---------------------------------------------------------------------
-- 3. 辅导员 / 院系管理员：看板访问等少量事件
-- ---------------------------------------------------------------------
INSERT INTO user_behavior_event (
    event_id, user_id, event_type, target_type, target_id,
    source, session_id, event_time, is_demo, created_at
)
WITH RECURSIVE seq (n) AS (
    SELECT 0
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 39
)
SELECT
    CONCAT('demo-staff-', LPAD(n, 3, '0')),
    ELT(1 + MOD(n, 2), @counselor_id, @admin_id),
    ELT(1 + MOD(n, 4), 'VIEW_DASHBOARD', 'VIEW_DASHBOARD', 'PAGE_VIEW', 'VIEW_JOB'),
    'PAGE',
    CASE WHEN MOD(n, 4) = 3 THEN 'job-square' ELSE 'dashboard-screen' END,
    'PAGE',
    CONCAT('demo-admin-', FLOOR(n / 10)),
    DATE_SUB(NOW(), INTERVAL (n * 35) MINUTE),
    1,
    DATE_SUB(NOW(), INTERVAL (n * 35) MINUTE)
FROM seq
WHERE (@counselor_id IS NOT NULL OR @admin_id IS NOT NULL);

-- ---------------------------------------------------------------------
-- 4. 推荐曝光快照：为 source=RECOMMEND 的行为补 3 倍曝光记录，
--    使“曝光 -> 点击/投递”的点击率口径自洽（曝光数 >= 点击数）。
-- ---------------------------------------------------------------------
INSERT INTO job_recommendation (
    user_id, job_id, score, strategy,
    match_reasons, feature_summary, batch_no, created_at
)
SELECT
    e.user_id,
    CAST(e.target_id AS UNSIGNED),
    ROUND(78 + MOD(CAST(e.target_id AS UNSIGNED) * 7 + m.k * 3, 20), 2),
    'PERSONALIZED',
    '["匹配你近期关注的岗位类型","岗位位于你关注的城市"]',
    '["岗位类型：实习","城市：杭州"]',
    CONCAT('demo-rec-', DATE_FORMAT(e.event_time, '%Y%m%d%H'),
           '-', e.user_id, '-', CAST(e.target_id AS UNSIGNED), '-', m.k),
    DATE_SUB(e.event_time, INTERVAL (20 + m.k * 5) SECOND)
FROM user_behavior_event e
JOIN (
    SELECT 1 AS k UNION ALL SELECT 2 UNION ALL SELECT 3
) m
WHERE e.is_demo = 1
  AND e.source = 'RECOMMEND'
  AND e.target_type = 'JOB'
  AND e.target_id REGEXP '^[0-9]+$';

-- ---------------------------------------------------------------------
-- 5. 重建演示账号的实时兴趣特征（派生数据）
--    权重口径与后端 BehaviorEventType 保持一致：
--    APPLY_JOB=5 / SEARCH_JOB=3 / CLICK_JOB=2 / VIEW_JOB=1 / 其他=0.5
-- ---------------------------------------------------------------------
DELETE f
FROM user_interest_feature f
JOIN sys_user u ON u.id = f.user_id
WHERE u.username IN ('student_demo', 'counselor_demo', 'admin_demo');

INSERT INTO user_interest_feature (
    user_id, feature_dim, feature_value, weight, event_count, last_event_time
)
SELECT
    user_id,
    'JOB_TYPE',
    job_type,
    SUM(CASE event_type
            WHEN 'APPLY_JOB' THEN 5
            WHEN 'SEARCH_JOB' THEN 3
            WHEN 'CLICK_JOB' THEN 2
            WHEN 'VIEW_JOB' THEN 1
            ELSE 0.5 END),
    COUNT(*),
    MAX(event_time)
FROM user_behavior_event
WHERE job_type IS NOT NULL
  AND event_type IN ('VIEW_JOB', 'CLICK_JOB', 'APPLY_JOB')
GROUP BY user_id, job_type
ON DUPLICATE KEY UPDATE
    weight = VALUES(weight),
    event_count = VALUES(event_count),
    last_event_time = VALUES(last_event_time);

INSERT INTO user_interest_feature (
    user_id, feature_dim, feature_value, weight, event_count, last_event_time
)
SELECT
    user_id,
    'CITY',
    city,
    SUM(CASE event_type
            WHEN 'APPLY_JOB' THEN 5
            WHEN 'CLICK_JOB' THEN 2
            WHEN 'VIEW_JOB' THEN 1
            ELSE 0.5 END),
    COUNT(*),
    MAX(event_time)
FROM user_behavior_event
WHERE city IS NOT NULL
  AND event_type IN ('VIEW_JOB', 'CLICK_JOB', 'APPLY_JOB')
GROUP BY user_id, city
ON DUPLICATE KEY UPDATE
    weight = VALUES(weight),
    event_count = VALUES(event_count),
    last_event_time = VALUES(last_event_time);

INSERT INTO user_interest_feature (
    user_id, feature_dim, feature_value, weight, event_count, last_event_time
)
SELECT
    user_id,
    'KEYWORD',
    keyword,
    SUM(3),
    COUNT(*),
    MAX(event_time)
FROM user_behavior_event
WHERE keyword IS NOT NULL
  AND event_type = 'SEARCH_JOB'
GROUP BY user_id, keyword
ON DUPLICATE KEY UPDATE
    weight = VALUES(weight),
    event_count = VALUES(event_count),
    last_event_time = VALUES(last_event_time);

-- 完成。大屏接口只对辅导员/院系管理员开放，数据范围由 DataScopeService 限定。
