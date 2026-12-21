-- ============================================================
-- 26-demo-cases.sql
-- 演示数据脚本：为演示账号 student_demo 补齐各业务模块的案例数据
-- 目的：避免演示时简历、投递、实习日志、面试、通知等页面为空
--
-- 特点：
--   1. 只处理演示账号 student_demo 的数据，不影响其他用户
--   2. 可重复执行（先清理该账号的演示数据，再重新插入）
--   3. 不修改任何表结构，只插入业务数据
--   4. 依赖已执行的脚本：01→05、08、10、13、14、15、17、19、20、21、22、25
--
-- 执行方式：DBeaver 连接 ai_student_job_agent 库，整段执行
-- 执行完成后：重新登录前端，进入各页面即可看到演示案例
-- ============================================================

-- ---------- 0. 前置检查 ----------
SET @studentId  = (SELECT id FROM sys_user WHERE username = 'student_demo' LIMIT 1);
SET @counselorId = (SELECT id FROM sys_user WHERE username = 'counselor_demo' LIMIT 1);
SET @hrId       = (SELECT id FROM sys_user WHERE username = 'hr_demo' LIMIT 1);

SELECT
    CASE WHEN @studentId IS NULL
         THEN '缺少 student_demo 账号，请先执行 17-demo-accounts.sql'
         ELSE CONCAT('演示学生ID = ', @studentId) END AS precheck_student,
    CASE WHEN @hrId IS NULL
         THEN '缺少 hr_demo 账号，实习评价将跳过'
         ELSE CONCAT('演示HR ID = ', @hrId) END AS precheck_hr;

-- ============================================================
-- 一、清理该账号历史演示数据（保证脚本可重复执行）
-- ============================================================
DELETE FROM interview_evaluation WHERE session_id IN (SELECT id FROM interview_session WHERE user_id = @studentId);
DELETE FROM interview_answer     WHERE user_id = @studentId;
DELETE FROM interview_question   WHERE session_id IN (SELECT id FROM interview_session WHERE user_id = @studentId);
DELETE FROM interview_session    WHERE user_id = @studentId;

DELETE FROM notification_message WHERE recipient_id = @studentId;

DELETE FROM internship_evaluation WHERE internship_id IN (SELECT id FROM internship_application WHERE student_id = @studentId);
DELETE FROM internship_log        WHERE student_id = @studentId;

DELETE FROM job_application    WHERE student_id = @studentId;
DELETE FROM job_match_record   WHERE student_id = @studentId;

DELETE FROM resume_diagnosis     WHERE user_id = @studentId;
DELETE FROM resume_parse_record  WHERE resume_id IN (SELECT id FROM resume WHERE user_id = @studentId);
DELETE FROM resume_version       WHERE resume_id IN (SELECT id FROM resume WHERE user_id = @studentId);
DELETE FROM resume               WHERE user_id = @studentId;

-- ============================================================
-- 二、简历：1 份可用简历 + 版本 + 解析记录 + 诊断报告
-- ============================================================
START TRANSACTION;

INSERT INTO resume (user_id, title, file_name, file_url, file_type, status)
VALUES (@studentId, 'Java后端开发实习简历', '王同学-Java后端实习简历.pdf',
        'demo/demo-resume-java.pdf', 'PDF', 'READY');
SET @resumeId = LAST_INSERT_ID();

INSERT INTO resume_version (resume_id, version_no, content_json) VALUES
(@resumeId, 1, '{
  "basicInfo": {"name": "王同学", "phone": "13800001234", "email": "student_demo@example.com", "city": "杭州"},
  "jobIntention": {"position": "Java后端开发实习生", "city": "杭州", "salary": "4000-6000"},
  "education": [{"school": "某某大学", "major": "软件工程", "degree": "本科", "startDate": "2022-09", "endDate": "2026-06"}],
  "skills": ["Java", "Spring Boot", "MySQL", "Redis", "Kafka", "Vue 3"],
  "projects": [
    {"name": "校园就业服务智能体", "role": "后端开发", "description": "基于 Spring Boot 与 Vue 3 的就业服务系统，负责实时通知与消息队列模块"},
    {"name": "道路病害智能检测系统", "role": "后端负责人", "description": "图像识别结果管理与统计接口开发"}
  ],
  "internships": [
    {"company": "某某科技有限公司", "position": "Java开发实习生", "startDate": "2025-07", "endDate": "2025-09"}
  ]
}');

SET @versionId = LAST_INSERT_ID();

INSERT INTO resume_parse_record (resume_id, raw_text, parsed_json, parse_status, parser_name) VALUES
(@resumeId,
 '王同学 软件工程 本科 2022-09 至 2026-06 求职意向 Java后端开发实习生 技能 Java Spring Boot MySQL Redis Kafka Vue3 项目经历 校园就业服务智能体 道路病害智能检测系统 实习经历 某某科技有限公司 Java开发实习生',
 '{"basicInfo":{"name":"王同学","city":"杭州"},"skills":["Java","Spring Boot","MySQL","Redis","Kafka","Vue 3"]}',
 'SUCCESS', 'LOCAL_RULE_PARSER_V1');

INSERT INTO resume_diagnosis (resume_id, user_id, target_position, score, report_json, source_type, model_name) VALUES
(@resumeId, @studentId, 'Java后端开发实习生', 82.50,
 '{
   "advantages": ["技术栈与目标岗位匹配度高", "有完整的项目与实习经历", "技能关键词覆盖主流后端技术"],
   "weaknesses": ["项目描述缺少量化结果", "实习成果没有具体数据支撑"],
   "suggestions": ["为每个项目补充可量化指标，例如接口耗时、并发量", "增加一段与目标岗位强相关的实习成果描述", "把技能按熟练度分层，突出核心能力"],
   "summary": "整体结构清晰、技术栈匹配，建议补充量化成果以提升竞争力。",
   "dimensions": [
     {"name": "内容完整度", "score": 84, "comment": "基本信息、教育、项目、实习齐全"},
     {"name": "岗位匹配度", "score": 86, "comment": "技术栈与目标岗位高度相关"},
     {"name": "表达规范性", "score": 78, "comment": "部分描述偏口语化，建议使用动作加结果句式"},
     {"name": "亮点突出度", "score": 80, "comment": "建议增加量化指标与个人贡献说明"}
   ],
   "disclaimer": "本报告由规则引擎生成，仅用于简历优化参考。"
 }',
 'RULE', 'LOCAL_RULE_PARSER_V1');

COMMIT;

-- ============================================================
-- 三、岗位投递：3 条不同状态（进行中 / 面试中 / 已录用）
-- 说明：岗位来自 08-job-matching.sql 的演示岗位，若岗位不足则自动少插
-- ============================================================
INSERT INTO job_application (job_id, student_id, resume_id, resume_version_id, status, applied_at)
SELECT j.id, @studentId, @resumeId, @versionId, 'REVIEWING', DATE_SUB(NOW(), INTERVAL 6 DAY)
FROM job_post j
WHERE j.status = 'PUBLISHED' AND j.deleted = 0
ORDER BY j.id LIMIT 1;

INSERT INTO job_application (job_id, student_id, resume_id, resume_version_id, status, applied_at)
SELECT j.id, @studentId, @resumeId, @versionId, 'INTERVIEW', DATE_SUB(NOW(), INTERVAL 4 DAY)
FROM job_post j
WHERE j.status = 'PUBLISHED' AND j.deleted = 0
ORDER BY j.id LIMIT 1 OFFSET 1;

INSERT INTO job_application (job_id, student_id, resume_id, resume_version_id, status, applied_at)
SELECT j.id, @studentId, @resumeId, @versionId, 'OFFERED', DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM job_post j
WHERE j.status = 'PUBLISHED' AND j.deleted = 0
ORDER BY j.id LIMIT 1 OFFSET 2;

-- 岗位匹配记录：2 条，用于岗位匹配页展示
INSERT INTO job_match_record (student_id, job_id, resume_version_id, match_score, match_reason, improvement_suggestion, source_type, model_name)
SELECT @studentId, j.id, @versionId, 86.50,
       '技术栈与岗位要求高度匹配，具备 Spring Boot 与 MySQL 项目经验。',
       '建议补充 Kafka 实际调优经验，并量化项目中的性能指标。',
       'RULE', 'LOCAL_RULE_MATCHER_V1'
FROM job_post j
WHERE j.status = 'PUBLISHED' AND j.deleted = 0
ORDER BY j.id LIMIT 1;

INSERT INTO job_match_record (student_id, job_id, resume_version_id, match_score, match_reason, improvement_suggestion, source_type, model_name)
SELECT @studentId, j.id, @versionId, 79.00,
       '后端基础能力符合要求，前端经验可作为加分项。',
       '建议补充一个完整的前后端联调案例，突出接口设计能力。',
       'RULE', 'LOCAL_RULE_MATCHER_V1'
FROM job_post j
WHERE j.status = 'PUBLISHED' AND j.deleted = 0
ORDER BY j.id LIMIT 1 OFFSET 1;

-- ============================================================
-- 四、实习：日志 2 条 + 三方评价 2 条
-- 依赖已有实习申请（12-internship-demo.sql 或 19-demo-scope-data.sql）
-- ============================================================
-- 若演示账号还没有实习申请，先创建一条，保证日志与评价有归属
INSERT INTO internship_application
(student_id, company_name, position_name, mentor_id, mentor_name, counselor_id,
 start_date, end_date, description, status)
SELECT @studentId, '杭州云启科技有限公司', 'Java后端开发实习生', @hrId, '演示企业HR', @counselorId,
       DATE_SUB(CURDATE(), INTERVAL 20 DAY), DATE_ADD(CURDATE(), INTERVAL 70 DAY),
       '参与企业级就业服务平台后端开发，负责实时通知与面试训练模块，按周提交实习日志并参加周会。',
       'IN_REVIEW'
WHERE @studentId IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM internship_application WHERE student_id = @studentId AND deleted = 0
  );

SET @internshipId = (
    SELECT id FROM internship_application
    WHERE student_id = @studentId AND deleted = 0
    ORDER BY id DESC LIMIT 1
);

INSERT INTO internship_log (internship_id, student_id, log_date, content, review_comment, reviewer_id, reviewed_at)
SELECT @internshipId, @studentId, DATE_SUB(CURDATE(), INTERVAL 3 DAY),
       '完成了实习单位开发环境的搭建，熟悉了项目代码结构与 Git 分支规范，认领了第一个接口开发任务。',
       '记录清晰，建议补充当天遇到的具体问题和解决方式。', @counselorId, DATE_SUB(NOW(), INTERVAL 2 DAY)
WHERE @internshipId IS NOT NULL;

INSERT INTO internship_log (internship_id, student_id, log_date, content)
SELECT @internshipId, @studentId, DATE_SUB(CURDATE(), INTERVAL 2 DAY),
       '完成岗位列表接口的分页与筛选逻辑，联调通过；学习了团队使用的接口文档规范，并补齐了自己负责接口的说明。'
WHERE @internshipId IS NOT NULL;

INSERT INTO internship_evaluation (internship_id, evaluator_id, evaluator_type, score, `comment`)
SELECT @internshipId, @hrId, 'COMPANY', 92.00,
       '学习能力强，能独立完成分配的开发任务，代码规范意识好，沟通及时。'
WHERE @internshipId IS NOT NULL AND @hrId IS NOT NULL;

INSERT INTO internship_evaluation (internship_id, evaluator_id, evaluator_type, score, `comment`)
SELECT @internshipId, @counselorId, 'SCHOOL', 88.00,
       '实习日志记录完整，岗位与专业匹配度高，建议在总结中补充量化成果。'
WHERE @internshipId IS NOT NULL AND @counselorId IS NOT NULL;

-- ============================================================
-- 五、AI 面试：1 场已完成（3 题全答全评）+ 1 场进行中（答 1 题）
-- ============================================================
START TRANSACTION;

-- 5.1 已完成的场次
INSERT INTO interview_session (user_id, job_id, scene_type, position, status, question_count, started_at, finished_at)
VALUES (@studentId,
        (SELECT id FROM job_post WHERE status = 'PUBLISHED' AND deleted = 0 ORDER BY id LIMIT 1),
        'TECH', 'Java后端开发实习生', 'FINISHED', 3,
        DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 40 MINUTE));
SET @s1 = LAST_INSERT_ID();

INSERT INTO interview_question (session_id, question_content, question_order) VALUES
(@s1, '请结合你做过的项目，说明你在 Java 后端开发中如何设计一个高并发的接口。', 1),
(@s1, 'MySQL 索引失效的常见场景有哪些？你在项目中是如何排查慢查询的？', 2),
(@s1, '如果让你设计一个消息通知系统，如何保证消息不丢失、不重复？', 3);

INSERT INTO interview_answer (session_id, question_id, user_id, answer_content) VALUES
(@s1, (SELECT id FROM interview_question WHERE session_id = @s1 AND question_order = 1), @studentId,
 '在校园就业服务项目中，我负责的通知接口需要支撑较多并发推送。首先我用 Redis 缓存热点数据，减少数据库压力；其次把耗时的推送逻辑改为异步，通过消息队列削峰；最后对接口做了限流和连接池参数调整。压测时用 JMeter 模拟并发，接口平均响应时间从 800ms 降到 200ms 左右。'),
(@s1, (SELECT id FROM interview_question WHERE session_id = @s1 AND question_order = 2), @studentId,
 '常见场景包括在索引列上使用函数、隐式类型转换、like 以百分号开头、联合索引不满足最左前缀等。我在项目中遇到过一次慢查询，是因为查询条件里对时间字段做了 date_format 处理，导致索引失效。排查时先用 explain 看执行计划，发现 type 是 all，改成范围查询后就走了索引，查询时间从 1.2 秒降到几十毫秒。'),
(@s1, (SELECT id FROM interview_question WHERE session_id = @s1 AND question_order = 3), @studentId,
 '我在项目里用的是事务内写业务表和 Outbox 表的方式。业务事务提交时通知记录一定落库，不会出现业务成功但通知丢失。发送环节用独立任务扫描 Outbox，配合消息队列的确认机制和重试策略；消费端用唯一键做幂等，前端再用事件 ID 去重。这样即使中间件短暂不可用，恢复后也能自动续发，不会丢消息也不会重复推送。');

INSERT INTO interview_evaluation (session_id, answer_id, logic_score, completeness_score, expression_score, total_score, evaluation, suggestions, source_type, model_name) VALUES
(@s1, (SELECT id FROM interview_answer WHERE session_id = @s1 LIMIT 1), 85, 80, 78, 81.40,
 '回答有明确的技术方案和压测数据支撑，逻辑层次清晰，但在缓存一致性与限流策略的取舍上说明略少。',
 '1. 补充缓存与数据库一致性方案\n2. 说明限流阈值的确定依据\n3. 用 STAR 结构组织项目背景',
 'AI', 'deepseek-chat'),
(@s1, (SELECT id FROM interview_answer WHERE session_id = @s1 ORDER BY id LIMIT 1 OFFSET 1), 82, 88, 84, 84.40,
 '能准确列举索引失效场景，并结合真实排查过程说明，完整性较好，表达清楚。',
 '1. 补充联合索引最左前缀的具体例子\n2. 说明 explain 中关注的关键字段',
 'AI', 'deepseek-chat'),
(@s1, (SELECT id FROM interview_answer WHERE session_id = @s1 ORDER BY id LIMIT 1 OFFSET 2), 90, 82, 86, 86.40,
 '从业务一致性、发送可靠性、消费幂等三个层面回答，逻辑严密，方案完整。',
 '1. 补充重试次数与死信处理的细节\n2. 说明分区键如何保证顺序',
 'AI', 'deepseek-chat');

-- 5.2 进行中的场次（只答 1 题，无评分，用于演示继续训练）
INSERT INTO interview_session (user_id, scene_type, position, status, question_count, started_at)
VALUES (@studentId, 'COMPREHENSIVE', '产品运营实习生', 'IN_PROGRESS', 3, DATE_SUB(NOW(), INTERVAL 3 HOUR));
SET @s2 = LAST_INSERT_ID();

INSERT INTO interview_question (session_id, question_content, question_order) VALUES
(@s2, '请做一段自我介绍，并说明你为什么选择这个岗位。', 1),
(@s2, '你如何面对团队中与他人意见不一致的情况？请举一个具体例子。', 2),
(@s2, '如果同时接到三个紧急任务，你会如何安排优先级？', 3);

INSERT INTO interview_answer (session_id, question_id, user_id, answer_content) VALUES
(@s2, (SELECT id FROM interview_question WHERE session_id = @s2 AND question_order = 1), @studentId,
 '我是一名软件工程专业的学生，平时喜欢做后端开发，也参与过几个完整的项目。选择这个岗位是因为我希望把技术能力和用户需求结合起来，产品运营能让我更直接地理解用户。');

COMMIT;

-- ============================================================
-- 六、通知消息：4 条（2 未读 + 2 已读，其中 1 条未送达用于演示补发）
-- event_id 固定值便于识别，脚本执行前已清理同一接收人的旧通知
-- ============================================================
INSERT INTO notification_message
(event_id, recipient_id, notification_type, title, content, biz_type, biz_id, delivered_at, read_at, created_at) VALUES
('demo-evt-0001', @studentId, 'INTERVIEW_FINISHED', 'AI 面试评分报告已生成',
 '你刚才完成的「Java后端开发实习生」技术岗训练已全部评分，综合得分 84.1，点击查看逐题点评与改进建议。',
 'INTERVIEW', CAST(@s1 AS CHAR), NULL, NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),

('demo-evt-0002', @studentId, 'INTERNSHIP_APPROVAL', '实习审批已通过',
 '你的实习申请已完成全部审批节点，可以开始记录实习日志了。',
 'INTERNSHIP', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),

('demo-evt-0003', @studentId, 'INTERNSHIP_COMPLETED', '实习三方评价已生成',
 '你的实习已办结，企业导师与学校老师均已提交评价，可在实习详情中查看。',
 'INTERNSHIP', NULL, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),

('demo-evt-0004', @studentId, 'INTERNSHIP_APPROVAL', '实习审批进度更新',
 '当前审批节点已通过，流程进入下一节点，请耐心等待。',
 'INTERNSHIP', NULL, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY));

-- ============================================================
-- 七、执行结果核对：每个模块都应有数据
-- ============================================================
SELECT '简历' AS module_name, COUNT(*) AS rows_created FROM resume WHERE user_id = @studentId
UNION ALL SELECT '简历版本',     COUNT(*) FROM resume_version WHERE resume_id = @resumeId
UNION ALL SELECT '简历解析记录', COUNT(*) FROM resume_parse_record WHERE resume_id = @resumeId
UNION ALL SELECT '简历诊断',     COUNT(*) FROM resume_diagnosis WHERE user_id = @studentId
UNION ALL SELECT '岗位投递',     COUNT(*) FROM job_application WHERE student_id = @studentId
UNION ALL SELECT '岗位匹配记录', COUNT(*) FROM job_match_record WHERE student_id = @studentId
UNION ALL SELECT '实习日志',     COUNT(*) FROM internship_log WHERE student_id = @studentId
UNION ALL SELECT '实习评价',     COUNT(*) FROM internship_evaluation
                WHERE internship_id IN (SELECT id FROM internship_application WHERE student_id = @studentId)
UNION ALL SELECT '面试场次',     COUNT(*) FROM interview_session WHERE user_id = @studentId
UNION ALL SELECT '面试题目',     COUNT(*) FROM interview_question
                WHERE session_id IN (SELECT id FROM interview_session WHERE user_id = @studentId)
UNION ALL SELECT '面试回答',     COUNT(*) FROM interview_answer WHERE user_id = @studentId
UNION ALL SELECT '面试评分',     COUNT(*) FROM interview_evaluation
                WHERE session_id IN (SELECT id FROM interview_session WHERE user_id = @studentId)
UNION ALL SELECT '通知消息',     COUNT(*) FROM notification_message WHERE recipient_id = @studentId;

-- ============================================================
-- 说明
-- 1. 简历的 file_url 指向 demo/demo-resume-java.pdf，仓库中不存在该文件。
--    - 简历列表、详情、诊断页可正常展示（数据来自数据库）
--    - 如需演示「在线预览 PDF」，请现场用学生账号上传一份真实 PDF，或用
--      resume_version.content_json 在线编辑功能演示
-- 2. 通知消息留了 1 条 delivered_at 为空的记录，用于演示「重连后补发」
-- 3. 若岗位数量不足 3 条，投递记录会自动少插，不报错
-- 4. 若没有实习申请记录，实习日志与评价会自动跳过，不报错
-- ============================================================
