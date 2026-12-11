USE ai_student_job_agent;

-- 实习管理模块演示数据（成员4 / feature/internship）。
-- 执行前提：已执行 01–05、10-internship.sql、11-internship-permissions.sql，且系统中至少存在 1 个已建档学生。
-- 作用：生成一条处于「企业导师审批」节点的演示实习申请，便于按文档演示完整三级审批 → 日志 → 三方评价流程。
-- 可重复执行：以企业名称 + 学生做存在性判断，不产生重复数据。
-- 说明：不写死任何账号密码；导师取系统中第一个 HR 账号，辅导员按学生班级匹配 org_counselor_class。

SET @student_id = (
    SELECT sp.user_id
    FROM student_profile sp
    JOIN sys_user u ON u.id = sp.user_id AND u.deleted = 0 AND u.status = 1
    ORDER BY sp.user_id
    LIMIT 1
);

SET @student_class_id = (
    SELECT class_id FROM student_profile WHERE user_id = @student_id LIMIT 1
);

SET @counselor_id = (
    SELECT counselor_id
    FROM org_counselor_class
    WHERE class_id = @student_class_id AND status = 1 AND deleted = 0
    ORDER BY id
    LIMIT 1
);

SET @mentor_id = (
    SELECT u.id
    FROM sys_user u
    JOIN sys_user_role ur ON ur.user_id = u.id
    JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'HR'
    WHERE u.deleted = 0 AND u.status = 1
    ORDER BY u.id
    LIMIT 1
);

START TRANSACTION;

INSERT INTO internship_application (
    student_id,
    company_name,
    position_name,
    mentor_id,
    mentor_name,
    counselor_id,
    start_date,
    end_date,
    description,
    status,
    deleted
)
SELECT
    @student_id,
    '成都天府软件有限公司',
    'Java 后端开发实习生',
    @mentor_id,
    (SELECT real_name FROM sys_user WHERE id = @mentor_id LIMIT 1),
    @counselor_id,
    CURDATE() - INTERVAL 7 DAY,
    CURDATE() + INTERVAL 80 DAY,
    '参与企业级管理系统后端开发，跟随企业导师完成需求分析、接口开发与联调，按周提交实习日志。',
    'IN_REVIEW',
    0
FROM DUAL
WHERE @student_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM internship_application
      WHERE student_id = @student_id
        AND company_name = '成都天府软件有限公司'
        AND deleted = 0
  );

SET @app_id = (
    SELECT id FROM internship_application
    WHERE student_id = @student_id AND company_name = '成都天府软件有限公司' AND deleted = 0
    ORDER BY id DESC
    LIMIT 1
);

SET @definition_id = (
    SELECT id FROM workflow_definition WHERE process_code = 'INTERNSHIP_APPROVAL' LIMIT 1
);

INSERT INTO workflow_instance (
    definition_id,
    business_type,
    business_id,
    current_node_code,
    current_assignee_id,
    status,
    started_at,
    deleted
)
SELECT
    @definition_id,
    'INTERNSHIP',
    @app_id,
    'COMPANY_REVIEW',
    @mentor_id,
    'RUNNING',
    NOW(),
    0
FROM DUAL
WHERE @app_id IS NOT NULL
  AND @definition_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM workflow_instance
      WHERE business_type = 'INTERNSHIP' AND business_id = @app_id AND deleted = 0
  );

INSERT INTO workflow_approval_record (
    instance_id,
    node_code,
    approver_id,
    `action`,
    `comment`,
    created_at
)
SELECT
    wi.id,
    'COMPANY_REVIEW',
    @student_id,
    'SUBMIT',
    '学生提交实习申请，等待企业导师审批',
    NOW()
FROM workflow_instance wi
WHERE wi.business_type = 'INTERNSHIP'
  AND wi.business_id = @app_id
  AND NOT EXISTS (
      SELECT 1 FROM workflow_approval_record r WHERE r.instance_id = wi.id
  );

COMMIT;

-- 执行后可自查：
-- SELECT id, student_id, company_name, position_name, status FROM internship_application ORDER BY id DESC LIMIT 5;
-- SELECT id, business_id, current_node_code, current_assignee_id, status FROM workflow_instance ORDER BY id DESC LIMIT 5;
