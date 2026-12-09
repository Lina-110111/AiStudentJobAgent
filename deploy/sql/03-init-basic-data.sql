USE ai_student_job_agent;

-- 以下角色为系统固定角色。
INSERT INTO sys_role (role_code, role_name, description, status, deleted)
VALUES
    ('STUDENT', '学生', '学生用户', 1, 0),
    ('COUNSELOR', '辅导员', '班级就业指导与实习审核', 1, 0),
    ('HR', '企业 HR', '企业岗位与招聘管理', 1, 0),
    ('COLLEGE_ADMIN', '院系管理员', '院系范围内的管理用户', 1, 0)
ON DUPLICATE KEY UPDATE
    role_name = VALUES(role_name),
    description = VALUES(description),
    status = 1,
    deleted = 0;

-- 以下组织与企业均为演示占位数据，不代表真实院系或真实企业。
INSERT INTO org_college (college_code, college_name, description, status, deleted)
VALUES ('DEMO_COLLEGE', '演示院系', '仅用于本地初始化演示', 1, 0)
ON DUPLICATE KEY UPDATE
    college_name = VALUES(college_name),
    status = 1,
    deleted = 0;

INSERT INTO org_class (college_id, class_code, class_name, grade_year, status, deleted)
SELECT id, 'DEMO_CLASS', '演示班级', 2024, 1, 0
FROM org_college
WHERE college_code = 'DEMO_COLLEGE'
ON DUPLICATE KEY UPDATE
    class_name = VALUES(class_name),
    status = 1,
    deleted = 0;

INSERT INTO company (company_code, company_name, industry, description, status, deleted)
VALUES ('DEMO_COMPANY', '演示企业', '演示行业', '仅用于本地初始化演示', 1, 0)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    status = 1,
    deleted = 0;
