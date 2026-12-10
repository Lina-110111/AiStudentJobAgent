USE ai_student_job_agent;

-- 政策问答与就业数据模块（成员6）数据库脚本。
-- 执行前提：已按顺序执行 01-create-database.sql、02-create-tables.sql、
--           03-init-basic-data.sql、04-auth-rbac.sql、05-user-management-permissions.sql。
-- 说明：
-- 1. 本脚本只新增表与演示数据，不修改任何已有表的字段。
-- 2. 与现有核心表保持一致，业务关联使用逻辑外键 + 索引，不建立物理外键。
-- 3. 演示政策统一标记 data_source = 'DEMO'，演示就业记录统一标记 is_demo = 1，
--    不代表任何官方文件或真实就业统计，仅用于课程项目功能演示。
-- 4. 脚本可重复执行：建表使用 IF NOT EXISTS，演示数据按唯一键或存在性判断去重。

-- ---------------------------------------------------------------
-- 1. 政策分类
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS policy_category (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_name VARCHAR(50) NOT NULL COMMENT '分类名称',
    description VARCHAR(255) NULL COMMENT '分类说明',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_policy_category_name (category_name),
    KEY idx_policy_category_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='就业政策分类表';

-- ---------------------------------------------------------------
-- 2. 就业政策
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS employment_policy (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_id BIGINT NOT NULL COMMENT '分类ID，逻辑关联 policy_category.id',
    title VARCHAR(200) NOT NULL COMMENT '政策标题',
    issuing_department VARCHAR(100) NULL COMMENT '发布部门',
    publish_date DATE NULL COMMENT '发布日期',
    content LONGTEXT NOT NULL COMMENT '政策正文',
    source_url VARCHAR(500) NULL COMMENT '政策来源链接',
    status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT草稿/PUBLISHED已发布/OFFLINE已下架',
    data_source VARCHAR(20) NOT NULL DEFAULT 'OFFICIAL' COMMENT 'OFFICIAL正式数据/DEMO演示数据',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employment_policy_title (title),
    KEY idx_employment_policy_category (category_id),
    KEY idx_employment_policy_status (status, deleted),
    KEY idx_employment_policy_publish_date (publish_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='就业政策表';

-- ---------------------------------------------------------------
-- 3. 政策知识片段（RAG 检索单元）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS policy_knowledge_chunk (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    policy_id BIGINT NOT NULL COMMENT '政策ID，逻辑关联 employment_policy.id',
    chunk_no INT NOT NULL DEFAULT 1 COMMENT '片段序号，从1开始',
    content TEXT NOT NULL COMMENT '片段正文',
    keywords VARCHAR(500) NULL COMMENT '检索关键词，逗号分隔',
    index_status VARCHAR(20) NOT NULL DEFAULT 'INDEXED' COMMENT 'PENDING待建/INDEXED已索引/FAILED失败',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_policy_chunk_no (policy_id, chunk_no),
    KEY idx_policy_chunk_index_status (index_status, deleted),
    KEY idx_policy_chunk_policy (policy_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='政策知识片段表';

-- ---------------------------------------------------------------
-- 4. 政策问答记录
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS policy_qa_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '提问用户ID，逻辑关联 sys_user.id',
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '会话ID，支持多轮问答',
    question VARCHAR(500) NOT NULL COMMENT '用户问题',
    answer MEDIUMTEXT NOT NULL COMMENT '回答内容',
    source_type VARCHAR(20) NOT NULL COMMENT 'MODEL大模型生成/RULE规则抽取',
    model_name VARCHAR(100) NULL COMMENT '模型名称，规则回答时为空',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_policy_qa_user (user_id, created_at),
    KEY idx_policy_qa_conversation (conversation_id, created_at),
    KEY idx_policy_qa_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='政策问答记录表';

-- ---------------------------------------------------------------
-- 5. 问答引用关系
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS policy_qa_citation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    qa_record_id BIGINT NOT NULL COMMENT '问答记录ID，逻辑关联 policy_qa_record.id',
    policy_id BIGINT NOT NULL COMMENT '政策ID，逻辑关联 employment_policy.id',
    chunk_id BIGINT NULL COMMENT '知识片段ID，逻辑关联 policy_knowledge_chunk.id',
    citation_order INT NOT NULL DEFAULT 1 COMMENT '引用顺序',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_policy_citation_order (qa_record_id, citation_order),
    KEY idx_policy_citation_policy (policy_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='政策问答引用表';

-- ---------------------------------------------------------------
-- 6. 学生就业记录（就业看板统计来源）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS student_employment_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id BIGINT NOT NULL COMMENT '学生用户ID，逻辑关联 sys_user.id',
    employment_status VARCHAR(30) NOT NULL COMMENT 'EMPLOYED已就业/FURTHER_STUDY升学/FLEXIBLE灵活就业/ENTREPRENEUR自主创业/UNEMPLOYED未就业',
    employment_type VARCHAR(30) NULL COMMENT 'FULL_TIME/PART_TIME/INTERNSHIP/CONTRACT/FLEXIBLE/SELF_EMPLOYED/NONE',
    company_id BIGINT NULL COMMENT '企业ID，可为空',
    industry VARCHAR(50) NULL COMMENT '就业行业',
    salary_amount DECIMAL(10,2) NULL COMMENT '月薪金额',
    statistics_date DATE NOT NULL COMMENT '统计日期',
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待核实/VERIFIED已核实',
    is_demo TINYINT NOT NULL DEFAULT 0 COMMENT '1演示数据 0真实数据',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_employment_student_date (student_id, statistics_date),
    KEY idx_employment_status (employment_status),
    KEY idx_employment_industry (industry),
    KEY idx_employment_statistics_date (statistics_date),
    KEY idx_employment_demo (is_demo, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='学生就业记录表';

-- ---------------------------------------------------------------
-- 7. 演示分类数据
-- ---------------------------------------------------------------
INSERT INTO policy_category (category_name, description, deleted)
VALUES
    ('就业补贴与帮扶', '求职创业补贴、就业见习补贴、社保补贴等资金类政策', 0),
    ('基层就业与选调', '选调生、三支一扶、西部计划、特岗教师等基层就业项目', 0),
    ('升学与见习实习', '升学考试、第二学士学位、实习协议与就业见习基地管理', 0),
    ('创业扶持', '创业担保贷款、创业补贴、孵化基地与税收优惠', 0),
    ('签约与劳动权益', '就业协议、劳动合同、试用期、薪酬与维权渠道', 0),
    ('落户与档案管理', '落户办理、档案转递、报到手续与组织关系转接', 0),
    ('重点群体就业帮扶', '困难毕业生、残疾毕业生、退役士兵等群体帮扶措施', 0)
ON DUPLICATE KEY UPDATE
    description = VALUES(description),
    deleted = 0;

-- ---------------------------------------------------------------
-- 8. 演示政策数据（54 条，全部标记 DEMO）
-- ---------------------------------------------------------------
INSERT INTO employment_policy (
    category_id, title, issuing_department, publish_date,
    content, source_url, status, data_source, deleted
)
VALUES
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '高校毕业生一次性求职创业补贴申领指南', '省人力资源和社会保障厅', '2026-03-12',
     '一、补贴对象。毕业年度内有就业意愿并积极求职的低保家庭、脱贫家庭、零就业家庭、残疾以及获得国家助学贷款的高校毕业生，可以申请一次性求职创业补贴。二、补贴标准。按每人一千元至一千五百元的标准一次性发放，具体标准由各地人社部门公布。三、申请材料。需要提交申请表、身份证、学生证、困难身份证明或助学贷款合同、本人银行卡账号。四、办理流程。学生向所在高校就业部门提交材料，高校审核汇总后报当地人社部门复核，复核通过后由财政部门将补贴发放至学生本人银行账户。五、办理时限。一般在学校集中受理期内办理，逾期不再补办，具体时间以学校通知为准。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '高校毕业生就业见习补贴实施办法', '省人力资源和社会保障厅', '2026-02-18',
     '一、政策目的。通过就业见习帮助离校未就业高校毕业生积累工作经验、提升就业能力。二、见习对象。离校两年内未就业的高校毕业生和十六至二十四岁失业青年。三、见习期限。一般为三至十二个月，同一人员只能参加一次就业见习。四、补贴标准。见习单位按当地最低工资标准的一定比例发放见习生活费，政府按规定给予见习补贴，并为见习人员购买人身意外伤害保险。五、申领流程。见习单位与见习人员签订见习协议，按月发放生活费并留存考勤记录，见习结束后向当地人社部门提交补贴申请，审核通过后拨付补贴资金。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '灵活就业社会保险补贴申请说明', '市人力资源和社会保障局', '2026-04-08',
     '一、补贴对象。毕业年度和离校两年内未就业的高校毕业生，以灵活就业身份参加职工基本养老保险和职工基本医疗保险的，可以申请社会保险补贴。二、补贴期限。最长不超过二十四个月，补贴期限不得重复享受。三、补贴标准。原则上按实际缴费额的一定比例给予补贴，具体比例由各市确定并公布。四、申请材料。身份证、毕业证书、灵活就业登记证明、社会保险缴费凭证和本人银行账户信息。五、办理方式。申请人可通过当地人社网上服务大厅或街道社区就业服务窗口提交申请，审核通过后按季度发放补贴。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '小微企业吸纳高校毕业生社会保险补贴政策', '省财政厅、省人力资源和社会保障厅', '2026-01-20',
     '一、补贴对象。招用毕业年度高校毕业生并签订一年以上劳动合同、依法缴纳社会保险费的小微企业。二、补贴内容。按企业为高校毕业生实际缴纳的基本养老保险费、基本医疗保险费、失业保险费和工伤保险费给予补贴，不包括个人应缴部分。三、补贴期限。最长不超过一年，同一毕业生不得重复享受。四、申报材料。营业执照、劳动合同、社会保险缴费明细、毕业生名单及毕业证书复印件。五、办理流程。企业向参保地人社部门提出申请，人社部门审核并公示后，由财政部门按规定拨付补贴资金。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '高校毕业生职业技能培训补贴申报流程', '市人力资源和社会保障局', '2026-05-06',
     '一、补贴范围。毕业年度高校毕业生参加政府补贴性职业技能培训并取得职业资格证书、职业技能等级证书或专项职业能力证书的，可以申请培训补贴。二、补贴标准。根据培训职业工种和课时确定，重点产业紧缺工种可适当提高补贴标准。三、申报主体。由承担培训任务的培训机构或企业统一申报，个人也可按规定自主申报。四、申报材料。培训计划、考勤记录、证书信息、学员身份信息和银行账户信息。五、审核发放。人社部门对培训和取证情况进行审核，审核结果公示无异议后发放补贴。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '困难毕业生求职交通补贴发放办法', '省教育厅', '2026-03-28',
     '一、发放对象。家庭经济困难且当年有求职面试需求的高校毕业生，重点向脱贫家庭、低保家庭和残疾毕业生倾斜。二、补贴用途。用于补助毕业生参加校外招聘、面试产生的城市间交通费用。三、补贴标准。按省内每次不超过二百元、省外每次不超过五百元的标准据实补助，每生每年累计不超过一千元。四、申请方式。学生在求职前向所在学院提出申请，提供面试通知或招聘活动证明，学院审核后报学校资助管理部门审批。五、资金发放。审批通过后由学校统一发放至学生本人账户，并保留发放记录备查。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '高校毕业生就业服务补贴项目清单', '市就业服务中心', '2026-06-10',
     '本市面向高校毕业生提供的就业服务补贴项目包括：职业介绍补贴、职业指导补贴、就业见习补贴、求职创业补贴、社会保险补贴、职业技能培训补贴和创业培训补贴。各项补贴的对象、标准、材料和办理时限在项目清单中逐项列明，申请人可按清单准备材料。就业服务中心提供线上查询和窗口咨询服务，申请人可通过网上服务大厅提交申请并查询办理进度。补贴资金实行专账管理，任何单位和个人不得虚报冒领，对弄虚作假行为将追回资金并依法依规处理。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '就业补贴与帮扶'),
     '高校毕业生到中小微企业就业补贴问答', '省人力资源和社会保障厅', '2026-04-22',
     '问：到中小微企业就业可以享受哪些补贴。答：符合条件的毕业生可享受一次性就业补贴，企业可享受吸纳就业社会保险补贴，具体以当地公布的政策为准。问：补贴是否需要个人申请。答：一次性就业补贴一般由个人提出申请，吸纳就业补贴由企业申报。问：签订劳动合同后多久可以申请。答：通常在依法缴纳社会保险费满三个月后申请，需提供劳动合同和缴费记录。问：在关联企业之间调动是否影响补贴。答：同一毕业生在同一企业重复就业不重复享受补贴。问：补贴发放时间。答：审核公示无异议后按规定拨付。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '选调生招录基本条件与报名流程', '省委组织部', '2025-11-15',
     '一、选调对象。一般为全日制普通高校应届优秀毕业生，部分省份面向服务基层项目人员定向选调。二、基本条件。具有中华人民共和国国籍，政治素质好，学习成绩优良，具备正常履行职责的身体条件，符合职位要求的学历学位和专业条件。三、报名流程。网上注册报名、资格初审、笔试、面试、体检、考察、公示和录用。四、材料要求。报名时需上传身份证、学生证、成绩单、获奖证明和学校推荐意见。五、注意事项。报考人员应如实填写信息，资格审查贯穿招录全过程，提供虚假材料的取消选调资格。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '三支一扶计划招募政策解读', '省人力资源和社会保障厅', '2026-04-02',
     '一、计划内容。招募高校毕业生到基层从事支教、支农、支医和帮扶乡村振兴服务。二、招募对象。一般为本省生源或本省高校应届毕业生，部分岗位放宽至离校两年内未就业毕业生。三、服务期限。两年，服务期间发放工作生活补贴并按规定缴纳社会保险。四、优惠政策。服务期满考核合格且考核结果优秀的，在公务员定向考录、事业单位专项招聘和考研加分等方面享受相应政策。五、报名方式。通过省人社厅网上报名系统报名，经资格审核、笔试、面试、体检和公示后派遣上岗。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '大学生志愿服务西部计划报名说明', '共青团省委', '2026-03-05',
     '一、项目定位。西部计划引导高校毕业生到西部基层开展志愿服务，服务领域包括基础教育、医疗卫生、农业科技、基层社会管理和青年工作。二、报名条件。普通高等学校应届毕业生或在读研究生，身心健康，能够适应基层工作环境。三、服务期限。一至三年，服务协议一年一签。四、保障措施。服务期间发放生活补贴，办理社会保险和人身意外伤害保险，提供必要的工作和生活条件。五、政策支持。服务期满且考核合格的志愿者，在升学、就业和公务员考录等方面按规定享受优惠政策。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '农村义务教育阶段学校教师特设岗位计划报考指南', '省教育厅', '2026-05-18',
     '一、计划定位。特岗教师计划面向农村义务教育阶段学校补充师资，服务期一般为三年。二、报考条件。具有相应教师资格证书，学历和专业符合岗位要求，年龄一般不超过三十周岁。三、招聘程序。网上报名、资格审查、笔试、面试、体检、考察和公示聘用。四、待遇保障。服务期间执行国家统一的工资制度和标准，按规定参加社会保险，享受同等条件下公办教师待遇。五、期满去向。服务期满考核合格且愿意留任的，按规定办理入编手续，也可自主择业并享受相关就业支持政策。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '基层就业学费补偿和国家助学贷款代偿政策', '省教育厅', '2026-02-26',
     '一、政策对象。到中西部地区和艰苦边远地区基层单位就业、服务期达到三年以上的高校毕业生。二、补偿标准。本专科生每生每年最高不超过一万二千元，研究生每生每年最高不超过一万六千元，具体按实际缴纳学费或获得的国家助学贷款金额确定。三、申请材料。就业协议或劳动合同、基层单位证明、学费缴纳凭证或助学贷款合同。四、办理流程。毕业生向原就读高校提交申请，高校审核公示后报省级学生资助管理部门审批。五、资金发放。审批通过后分年度补偿或代偿，服务期未满离开基层单位的停止发放。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '社区工作者专项招聘政策说明', '市民政局', '2026-06-02',
     '一、招聘对象。面向社会公开招聘社区工作者，鼓励高校毕业生到社区就业。二、基本条件。遵守法律法规，具有良好的政治素质和道德品行，具备岗位所需的专业或技能条件。三、招聘程序。发布公告、网上报名、资格初审、笔试、面试、体检、考察和公示聘用。四、薪酬待遇。社区工作者薪酬由基本工资、绩效工资和津贴补贴构成，按规定缴纳社会保险和住房公积金。五、职业发展。建立社区工作者职业体系，畅通向社区党组织书记、居委会主任等岗位发展的通道。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '基层就业与选调'),
     '基层医疗卫生机构专项招聘政策问答', '省卫生健康委员会', '2026-05-25',
     '问：基层医疗卫生机构专项招聘面向哪些人。答：主要面向医学类高校毕业生，部分岗位面向取得执业资格的往届毕业生。问：是否需要参加统一笔试。答：由各地根据岗位特点确定，紧缺专业可采取面试或直接考核的方式招聘。问：服务期限有何要求。答：部分岗位约定最低服务年限，一般为五年，未满服务期离职需按协议承担相应责任。问：待遇如何保障。答：按规定执行事业单位岗位绩效工资制度，并享受基层卫生人才相关补助政策。问：在哪里查看招聘公告。答：可通过省卫生健康委官网和各地人社部门网站查询。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '硕士研究生招生考试报名注意事项', '省教育考试院', '2026-09-20',
     '一、报名时间。网上预报名和正式报名一般在每年九月至十月进行，逾期不再补报。二、报名方式。考生登录中国研究生招生信息网填报信息并完成网上确认。三、报考条件。应届本科毕业生、具有国家承认本科学历的人员以及符合条件的高职高专毕业生可按要求报考。四、材料准备。身份证、学历学籍证明、报考点要求的其他材料。五、注意事项。考生应准确填写报考类别和学习方式，报名信息经确认后不得修改，因信息填写错误造成的后果由考生本人承担。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '专升本考试报名与志愿填报说明', '省教育考试院', '2026-01-08',
     '一、报名对象。省内普通高校应届高职高专毕业生和符合条件的退役大学生士兵。二、报名流程。网上报名、资格审核、缴费、打印准考证和参加考试。三、考试科目。一般包括公共基础课和专业综合课，具体科目由省教育考试院公布。四、志愿填报。考生在规定时间内填报院校和专业志愿，实行平行志愿投档录取。五、录取规则。按考生成绩和志愿顺序投档，由招生院校择优录取，录取后不得再参加当年普通高考录取。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '第二学士学位招生政策解读', '省教育厅', '2026-05-12',
     '一、招生对象。普通高校本科毕业并获得学士学位的应届毕业生，以及近三年毕业且未就业的往届生。二、培养方式。全日制学习，学制两年，按第二学士学位专业培养方案组织教学。三、报名方式。考生直接向招生高校报名，参加高校组织的考核或考试。四、毕业待遇。完成规定课程和学分、符合学位授予条件的，颁发第二学士学位毕业证书和学位证书，按应届毕业生身份办理就业手续。五、注意事项。报考专业一般应与原本科专业分属不同学科门类，具体以高校招生简章为准。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '高校毕业生实习协议签订指引', '省人力资源和社会保障厅', '2026-03-18',
     '一、适用情形。在校学生到企业进行岗位实习，尚未建立劳动关系的，应当签订实习协议。二、协议内容。应明确实习岗位、实习期限、实习时间、实习报酬、劳动保护和意外伤害保险等事项。三、权益保障。实习单位不得安排学生从事高空、井下、放射性等危险性作业，不得安排学生加班和夜班。四、报酬约定。实习报酬不得低于当地规定的最低标准，并按约定周期足额发放。五、争议处理。实习期间发生争议，可向学校就业部门、人社部门或劳动保障监察机构反映。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '就业见习基地认定与管理办法', '市人力资源和社会保障局', '2026-02-09',
     '一、认定条件。具有独立法人资格、经营状况良好、能够提供一定数量见习岗位并配备指导人员的企业和事业单位，可以申请认定为就业见习基地。二、认定程序。单位提出申请，人社部门实地评估并公示，公示无异议后认定为见习基地。三、管理要求。见习基地应与见习人员签订见习协议，制定见习计划，按月发放见习生活费并购买人身意外伤害保险。四、考核管理。人社部门对见习基地实行年度考核，对提供岗位质量不高或存在违规行为的取消认定资格。五、补贴支持。按规定给予见习补贴，见习期满留用率高的基地可优先支持。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '出国留学档案与就业手续办理说明', '省教育厅留学服务中心', '2026-04-15',
     '一、档案存放。自费出国留学毕业生可将档案存放在户籍所在地公共就业和人才服务机构，也可按规定由学校暂存。二、户口处理。毕业生出国留学前可按规定将户口迁回原籍。三、回国就业。留学人员回国就业可按规定办理学历学位认证，凭认证结果和用人单位录用材料办理就业报到手续。四、材料准备。护照、签证、录取通知书、学历学位证书和认证报告。五、注意事项。档案不得由个人保管，不得私自拆封，转递时应通过机要通信或专人送达方式办理。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '研究生支教团招募政策说明', '省教育厅', '2026-05-28',
     '一、项目内容。研究生支教团选拔优秀应届本科毕业生和在读研究生到中西部地区中小学开展为期一年的支教服务。二、选拔条件。政治素质好，学习成绩优良，具备较强的教学和组织能力，身心健康。三、选拔程序。学生自愿报名，学院推荐，学校组织面试和考察，公示无异议后确定名单。四、保障措施。服务期间保留研究生入学资格或学籍，发放生活补贴并办理保险。五、期满政策。服务期满考核合格，按规定享受升学就业相关优惠政策，表现优秀的在评优评先中优先考虑。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '升学与见习实习'),
     '高职扩招与技能提升衔接政策问答', '省教育厅', '2026-06-16',
     '问：高职扩招面向哪些群体。答：主要面向普通高中毕业生、中职毕业生、退役军人、下岗失业人员、农民工和新型职业农民等群体。问：采取什么考试方式。答：实行分类考试、综合评价，文化素质与职业技能相结合。问：学习形式有哪些。答：有全日制和弹性学制两种形式，弹性学制适合在职人员。问：能否申请资助。答：符合条件的可按规定申请国家奖助学金和助学贷款。问：毕业后待遇如何。答：修满学分达到毕业要求的，颁发普通高等学校专科毕业证书，与普通高校毕业生享受同等待遇。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '高校毕业生创业担保贷款申请指南', '省人力资源和社会保障厅、人民银行省分行', '2026-03-02',
     '一、支持对象。高校毕业生自主创业或合伙创业，可申请创业担保贷款。二、贷款额度。个人最高不超过三十万元，合伙创业可按人数适当提高额度，小微企业最高不超过四百万元。三、贷款期限。个人贷款期限最长不超过三年，可按规定展期一次。四、贴息政策。对符合条件的贷款，财政部门按规定给予贴息支持，个人承担部分利率上限受到约束。五、办理流程。申请人向创业地人社部门提交申请，经资格审核后由经办银行办理贷款手续，需提供营业执照、身份证明和经营场所证明。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '大学生创业补贴申领条件说明', '市人力资源和社会保障局', '2026-01-26',
     '一、补贴对象。在校大学生和毕业五年内的高校毕业生，在本市首次创办企业或从事个体经营并正常经营一定期限的，可以申请一次性创业补贴。二、补贴标准。一次性创业补贴标准由各市确定，一般在五千元至一万元之间。三、申请条件。领取营业执照并正常经营满六个月以上，依法纳税或办理就业登记。四、申请材料。营业执照、身份证明、毕业证书、银行账户信息和经营情况证明。五、办理流程。申请人向创业地人社部门提出申请，审核公示后发放补贴，同一创业者只能享受一次。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '创业孵化基地入驻与场地补贴政策', '市科学技术局', '2026-04-11',
     '一、入驻对象。高校毕业生创办的科技型中小企业、大学生创业团队和初创期小微企业。二、入驻条件。项目符合产业导向，具有一定的技术含量和市场前景，企业注册地和主要研发经营场所在基地内。三、支持内容。提供办公场地、共享设施、创业辅导、政策申报和投融资对接服务，入驻期内按规定减免场地租金。四、补贴标准。对符合条件的入驻企业按实际使用面积给予场地补贴，补贴期限一般不超过三年。五、退出机制。孵化期满或不再符合条件的应按时退出，并办理相关手续。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '高校毕业生自主创业税收优惠政策指引', '省税务局', '2026-02-14',
     '一、优惠对象。毕业年度内高校毕业生从事个体经营的，以及招用符合条件的登记失业人员就业的企业。二、优惠内容。从事个体经营的，按规定限额依次扣减增值税、城市维护建设税、教育费附加、地方教育附加和个人所得税。三、执行期限。按现行政策规定的期限执行，具体起止时间以税务部门公告为准。四、办理方式。纳税人在申报时自行判断是否符合条件，通过填报申报表享受优惠并留存相关资料备查。五、注意事项。优惠政策不得重复享受，纳税人应对申报材料的真实性负责。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '大学生创新创业训练计划项目管理办法', '省教育厅', '2026-05-09',
     '一、项目类型。分为创新训练项目、创业训练项目和创业实践项目三类。二、申报对象。全日制在校本科生和研究生，鼓励跨学科、跨年级组建团队。三、申报流程。学生自主选题、组建团队、确定指导教师，经学院审核后报学校评审立项。四、项目管理。项目实行中期检查和结题验收，对进展良好的项目给予滚动支持，对无故中止的项目收回经费。五、成果转化。鼓励项目成果参加创新创业竞赛，符合条件的可优先入驻学校创业孵化基地。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '创业培训补贴与创业指导服务说明', '市就业服务中心', '2026-06-08',
     '一、培训对象。有创业意愿和培训需求的高校毕业生、失业人员和返乡创业人员。二、培训内容。包括创业意识、创业计划、市场分析、财务管理、风险控制和政策法规等模块。三、补贴标准。参加创业培训并取得培训合格证书的，按规定给予培训补贴，补贴标准按培训课时和课程类型确定。四、创业指导。公共就业服务机构提供开业指导、政策咨询、项目推介和专家结对帮扶服务。五、申领方式。由培训机构统一申报补贴，个人可通过公共就业服务窗口预约创业指导服务。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '创业扶持'),
     '个体工商户登记与创业开业补贴问答', '市市场监督管理局', '2026-04-30',
     '问：高校毕业生办理个体工商户登记需要哪些材料。答：一般需要身份证、经营场所使用证明和登记申请书，可通过线上平台全程电子化办理。问：是否需要实地经营场所。答：按现行规定可以使用网络经营场所作为经营场所登记。问：开业补贴如何申请。答：在办理营业执照并正常经营后，向创业地人社部门提交申请，提供营业执照和经营证明。问：补贴多久发放。答：审核公示无异议后按规定拨付。问：登记后可以变更经营范围吗。答：可以依法申请变更登记，涉及许可项目的应先取得相应许可。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '高校毕业生就业协议书签订与违约处理说明', '省教育厅', '2026-03-09',
     '一、协议性质。就业协议书是毕业生、学校与用人单位签订的就业约定，用于明确三方权利义务和办理就业手续。二、签订流程。毕业生与用人单位达成就业意向后签订协议，经学校就业部门鉴证登记后生效。三、违约处理。一方违约应按协议约定承担违约责任，毕业生违约需征得用人单位同意并办理违约手续，学校方可发放新的就业协议书。四、注意事项。签订前应仔细阅读岗位、薪酬、服务期和违约金条款，不得同时与多家单位签订协议。五、争议解决。发生争议可先协商，协商不成的可申请调解或依法提起诉讼。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '劳动合同必备条款与试用期规定解读', '省人力资源和社会保障厅', '2026-01-15',
     '一、必备条款。劳动合同应当具备用人单位名称和住所、劳动者姓名和身份证件号码、合同期限、工作内容和工作地点、工作时间和休息休假、劳动报酬、社会保险、劳动保护等条款。二、试用期期限。合同期限三个月以上不满一年的，试用期不得超过一个月；一年以上不满三年的，不得超过二个月；三年以上固定期限和无固定期限的，不得超过六个月。三、试用期限制。同一用人单位与同一劳动者只能约定一次试用期，试用期包含在劳动合同期限内。四、违法后果。用人单位违法约定试用期的，由劳动行政部门责令改正并按规定支付赔偿金。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '毕业生入职体检与背景调查合规提示', '市人力资源和社会保障局', '2026-05-20',
     '一、体检要求。用人单位不得将乙肝病毒血清学指标作为入职体检项目，不得以传染病病原携带者为由拒绝录用。二、体检费用。除国家规定由用人单位承担的情形外，体检费用应由用人单位与劳动者协商确定，不得强制毕业生承担不合理费用。三、背景调查。开展背景调查应取得毕业生书面授权，调查范围限于与岗位直接相关的内容。四、个人信息保护。用人单位收集个人信息应遵循合法、正当、必要原则，不得超范围收集和泄露。五、维权渠道。毕业生认为权益受到侵害的，可向人社部门投诉举报。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '试用期工资与加班费计算问答', '省人力资源和社会保障厅', '2026-02-20',
     '问：试用期工资最低标准是多少。答：不得低于本单位相同岗位最低档工资或者劳动合同约定工资的百分之八十，并不得低于当地最低工资标准。问：加班费如何计算。答：工作日延长工作时间的按不低于工资的百分之一百五十支付，休息日安排工作又不能补休的按百分之二百支付，法定休假日安排工作的按百分之三百支付。问：加班需要审批吗。答：用人单位应建立加班审批制度，但不得以未审批为由否认实际加班事实。问：工资被拖欠怎么办。答：可向劳动保障监察机构投诉或申请劳动仲裁。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '解除劳动合同经济补偿适用情形说明', '省人力资源和社会保障厅', '2026-04-06',
     '一、适用情形。用人单位与劳动者协商一致解除、劳动者因用人单位未按约定提供劳动保护或未足额支付劳动报酬解除、用人单位依法进行经济性裁员等情形，用人单位应支付经济补偿。二、计算标准。按劳动者在本单位工作的年限，每满一年支付一个月工资，六个月以上不满一年的按一年计算，不满六个月的支付半个月工资。三、工资基数。按劳动者解除合同前十二个月的平均工资计算，高于当地上年度职工月平均工资三倍的按三倍封顶。四、支付时间。用人单位应在解除或终止劳动合同时一次性支付。五、救济途径。未依法支付的，劳动者可申请劳动仲裁。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '就业歧视投诉举报渠道说明', '省人力资源和社会保障厅', '2026-03-25',
     '一、禁止情形。用人单位招聘不得以性别、民族、宗教信仰、残疾、户籍、地域等与岗位无关的因素设置歧视性条件。二、招聘信息规范。招聘公告不得含有性别歧视、民族歧视等内容，不得询问婚育情况作为录用条件。三、投诉渠道。毕业生可通过人社部门投诉举报电话、网上信访平台或劳动保障监察机构现场反映。四、处理流程。受理后由人社部门调查核实，对存在就业歧视行为的责令改正，并依法依规处理。五、证据留存。投诉时应尽量提供招聘公告截图、聊天记录和面试通知等证据材料。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '劳务派遣与外包用工区别提示', '市人力资源和社会保障局', '2026-06-12',
     '一、劳务派遣。由劳务派遣单位与劳动者签订劳动合同，派遣到用工单位工作，一般适用于临时性、辅助性和替代性岗位，用工比例不得超过用工总量的百分之十。二、业务外包。发包单位将业务发包给承包单位，由承包单位自行组织人员完成，劳动者与承包单位建立劳动关系。三、主要区别。劳务派遣中用工单位直接管理劳动者，业务外包中发包单位不直接管理承包单位员工。四、风险提示。毕业生签约前应确认劳动合同签订主体，避免出现假外包真派遣情形。五、维权建议。发现用工形式不规范的，可向人社部门咨询或投诉。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '签约与劳动权益'),
     '毕业生三方协议与劳动合同衔接问答', '省教育厅', '2026-05-14',
     '问：三方协议能代替劳动合同吗。答：不能，三方协议是就业约定，劳动关系以劳动合同为准，入职后应在一个月内签订书面劳动合同。问：三方协议约定的薪酬与劳动合同不一致怎么办。答：应以劳动合同约定为准，毕业生应在签约前与用人单位核实薪酬结构。问：未签订劳动合同如何维权。答：可要求用人单位补签，超过一个月未签订的，可主张双倍工资差额。问：违约金约定是否有效。答：除专项培训和竞业限制情形外，用人单位不得与劳动者约定由劳动者承担违约金。问：解约后档案如何处理。答：应及时办理改派或档案转递手续。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '应届毕业生落户办理指南', '市公安局人口管理支队', '2026-02-05',
     '一、办理对象。普通高校应届毕业生，符合当地人才引进落户条件的，可申请办理落户。二、基本材料。身份证、毕业证书、就业报到材料或劳动合同、落户地址证明。三、办理流程。申请人向拟落户地公安机关提交申请，材料齐全的当场受理，审核通过后办理户口迁移和落户登记。四、落户地址。可按自有房产、直系亲属房产、单位集体户或人才集体户顺序选择。五、注意事项。落户政策存在地区差异，应以拟落户地公安机关公布的最新政策为准，材料应真实有效。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '高校毕业生档案转递流程说明', '省人才服务中心', '2026-01-30',
     '一、档案内容。毕业生档案包括学籍材料、成绩单、毕业生登记表、奖惩材料和党团组织材料等。二、转递方式。档案应通过机要通信、专人送取或邮政特快专递转递，严禁个人自带档案。三、接收单位。已就业毕业生档案转至具有档案管理权限的用人单位或公共就业和人才服务机构，未就业毕业生可转至户籍所在地公共就业和人才服务机构。四、办理流程。毕业生确认接收单位后向学校提出转递申请，学校审核后统一办理转递手续。五、查询方式。可通过人才服务机构网上平台查询档案到达情况。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '报到证取消后就业手续办理问答', '省教育厅', '2026-03-16',
     '问：报到证取消后还需要办理报到手续吗。答：不再使用就业报到证，毕业生可凭毕业证书、劳动合同等材料办理落户、档案转递等手续。问：就业手续在哪里办理。答：可通过学校就业部门和公共就业服务机构办理，部分地区已实现网上办理。问：档案接收单位如何确定。答：根据就业单位和户籍情况确定，机关事业单位和国有企业一般具有档案管理权限。问：改派手续还需要吗。答：不再办理传统改派手续，变更就业单位后按档案转递规定办理即可。问：材料丢失如何补办。答：向原毕业学校申请补办相关证明。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '集体户口挂靠与迁出办理说明', '市人才服务中心', '2026-04-19',
     '一、挂靠对象。在本地就业但无自有房产、用人单位无集体户的高校毕业生，可将户口挂靠在人才服务中心集体户。二、挂靠材料。身份证、毕业证书、劳动合同、无房证明和集体户挂靠申请表。三、挂靠期限。一般按当地规定执行，落实自有房产或单位集体户后应及时迁出。四、迁出流程。申请人携带身份证和迁入地准迁材料到集体户管理部门办理迁出手续。五、注意事项。集体户人员应保持联系方式畅通，及时办理婚姻、生育等户籍信息变更登记。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '毕业生党员组织关系转接指引', '省委组织部', '2026-05-08',
     '一、转接原则。已落实工作单位的毕业生党员，应将组织关系转至工作单位党组织；未落实工作单位的，可转至居住地或户籍所在地党组织。二、办理方式。通过全国党员管理信息系统办理线上转接，无法线上办理的可使用纸质介绍信。三、所需信息。接收党组织名称、党组织代码和本人联系方式。四、办理时限。介绍信应在有效期内办理，逾期应重新开具。五、注意事项。毕业生党员应及时报到并参加组织生活，预备党员应主动向接收党组织说明转正时间。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '人才引进落户积分计算说明', '市人力资源和社会保障局', '2026-06-04',
     '一、积分构成。人才引进落户积分一般包括学历学位、年龄、社会保险缴费年限、居住年限、纳税和职业技能等指标。二、学历积分。本科、硕士和博士按不同分值计分，具体分值以当年公布的政策为准。三、社保积分。按规定参加社会保险并连续缴费的，按缴费年限累计计分。四、申报流程。申请人通过人才服务网上平台填报信息并上传材料，人社部门审核积分并公示。五、注意事项。提供虚假材料骗取落户资格的，取消资格并纳入信用记录。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '毕业生人事代理服务办理指南', '省人才服务中心', '2026-04-24',
     '一、服务对象。未落实工作单位或所在单位不具备档案管理权限的高校毕业生。二、服务内容。包括档案保管、出具相关证明、代办社会保险和职称申报咨询等服务。三、办理材料。身份证、毕业证书、就业报到材料和委托代理申请表。四、办理方式。可到人才服务中心现场办理，也可通过网上服务平台提交申请。五、注意事项。人事代理关系建立后应按规定缴纳服务费用，联系方式变更应及时告知代理机构。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '落户与档案管理'),
     '档案材料缺失补办流程说明', '市人才服务中心', '2026-05-30',
     '一、常见缺失材料。毕业生登记表、成绩单、党团组织材料、奖惩材料和实习鉴定等。二、补办原则。由材料形成单位负责补办，个人不得自行伪造或涂改档案材料。三、办理流程。档案保管单位出具缺失材料清单，毕业生联系原毕业学校或相关单位补办，补办材料密封后按规定转递。四、办理时限。各材料形成单位办理时限不同，建议尽早提出申请。五、注意事项。补办期间档案不得转递，待材料补齐后再办理转递手续。',
     NULL, 'PUBLISHED', 'DEMO', 0),

    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '脱贫家庭毕业生就业帮扶政策说明', '省教育厅', '2026-03-06',
     '一、帮扶对象。建档立卡脱贫家庭和防止返贫监测对象家庭的高校毕业生。二、帮扶措施。建立一人一档、一人一策帮扶台账，优先提供岗位信息、就业见习和技能培训机会。三、资金支持。符合条件的可申请求职创业补贴、助学贷款代偿和临时困难补助。四、就业服务。学校安排专人结对帮扶，提供简历修改、面试指导和岗位推荐服务。五、跟踪服务。对离校未就业的脱贫家庭毕业生，公共就业服务机构持续提供就业援助直至实现就业。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '残疾毕业生就业援助办法', '省残疾人联合会、省人力资源和社会保障厅', '2026-02-11',
     '一、援助对象。持有残疾人证的高校毕业生。二、就业服务。公共就业服务机构提供职业能力评估、职业指导和岗位推荐，机关事业单位按比例安排残疾人就业。三、补贴政策。用人单位招用残疾毕业生并签订劳动合同、缴纳社会保险的，可按规定享受岗位补贴和社保补贴。四、创业支持。残疾毕业生自主创业的，可优先申请创业担保贷款和场地补贴。五、权益保障。用人单位不得因残疾拒绝录用符合条件的毕业生，不得在薪酬福利方面差别对待。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '零就业家庭毕业生就业帮扶流程', '市人力资源和社会保障局', '2026-04-13',
     '一、认定条件。家庭成员均处于失业状态且无稳定收入来源的家庭，可申请零就业家庭认定。二、申请材料。户口簿、家庭成员身份证明、失业登记证明和收入情况说明。三、帮扶措施。认定为城镇零就业家庭的，至少安排一名成员实现就业，提供公益性岗位托底安置。四、服务流程。社区受理申请并核实情况，街道审核后报区人社部门认定，认定后制定帮扶方案。五、动态管理。家庭就业状况发生变化应及时报告，实现稳定就业后按规定退出帮扶范围。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '长期失业青年就业帮扶服务说明', '市就业服务中心', '2026-05-16',
     '一、服务对象。登记失业时间较长、就业困难的青年群体，重点包括离校两年内未就业高校毕业生。二、服务内容。提供失业登记、职业指导、岗位推荐、技能培训和就业见习等一站式服务。三、帮扶方式。建立实名制服务台账，明确帮扶责任人，定期跟踪就业进展。四、政策支持。参加技能培训的可享受培训补贴，通过公益性岗位安置的按规定给予岗位补贴和社保补贴。五、退出机制。实现就业或升学后及时更新台账信息，做到帮扶记录完整可查。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '女毕业生就业权益保障提示', '省妇女联合会、省人力资源和社会保障厅', '2026-03-21',
     '一、平等就业。用人单位招用人员不得以性别为由拒绝录用符合条件的女性毕业生，不得在劳动合同中限制女职工结婚生育。二、招聘规范。招聘公告和面试过程中不得询问婚育情况，不得将妊娠测试作为入职体检项目。三、特殊保护。女职工在孕期、产期、哺乳期内，用人单位不得随意解除劳动合同。四、投诉渠道。遭遇就业性别歧视的，可向人社部门、妇联投诉举报。五、证据留存。建议保留招聘信息截图、面试记录和沟通记录，便于维权举证。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '退役大学生士兵就业优待政策问答', '省退役军人事务厅', '2026-01-19',
     '问：退役大学生士兵复学有哪些政策。答：可按规定申请复学，服役期间保留学籍，复学后可申请调整专业。问：考研有何优待。答：符合条件的退役大学生士兵可报考专项计划，或在普通计划中享受初试加分。问：就业有何支持。答：机关事业单位和国有企业招录时按规定设置定向岗位，公共就业服务机构提供专项就业服务。问：创业有何扶持。答：可申请创业担保贷款、创业补贴和免费创业培训。问：如何办理优待手续。答：携带退役证明和学籍材料到学校及退役军人事务部门办理。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '少数民族毕业生就业帮扶措施说明', '省民族宗教事务委员会', '2026-05-22',
     '一、帮扶原则。坚持平等就业与重点帮扶相结合，尊重少数民族毕业生的就业意愿和风俗习惯。二、服务措施。提供国家通用语言文字培训、职业指导和岗位推荐，鼓励到民族地区就业创业。三、政策支持。到民族地区基层就业的毕业生，按规定享受学费补偿和助学贷款代偿政策。四、校企合作。支持高校与民族地区企业建立实习实训基地，拓宽就业渠道。五、权益保障。用人单位不得以民族、宗教信仰为由设置歧视性招聘条件，违者依法处理。',
     NULL, 'PUBLISHED', 'DEMO', 0),
    ((SELECT id FROM policy_category WHERE category_name = '重点群体就业帮扶'),
     '就业困难人员认定与援助政策解读', '省人力资源和社会保障厅', '2026-06-14',
     '一、认定范围。包括零就业家庭成员、享受最低生活保障人员、残疾人员、连续失业一年以上人员等。二、认定程序。本人向常住地公共就业服务机构提出申请，提供身份证明和困难情况材料，经审核公示后认定为就业困难人员。三、援助措施。提供个性化职业指导、岗位推荐、技能培训和公益性岗位安置。四、补贴政策。通过公益性岗位安置的，按规定给予岗位补贴和社会保险补贴。五、动态管理。就业困难人员实现就业或情况发生变化后，应及时办理退出认定手续。',
     NULL, 'PUBLISHED', 'DEMO', 0)
ON DUPLICATE KEY UPDATE
    category_id = VALUES(category_id),
    issuing_department = VALUES(issuing_department),
    publish_date = VALUES(publish_date),
    content = VALUES(content),
    source_url = VALUES(source_url),
    status = 'PUBLISHED',
    data_source = 'DEMO',
    deleted = 0;

-- ---------------------------------------------------------------
-- 9. 为演示政策生成知识片段
--    第 1 段取正文前 260 字，第 2 段取剩余内容；正式环境由后端重建接口按句切分。
-- ---------------------------------------------------------------
INSERT INTO policy_knowledge_chunk (policy_id, chunk_no, content, keywords, index_status, deleted)
SELECT
    policy_row.id,
    1,
    SUBSTRING(policy_row.content, 1, 260),
    CONCAT(category_row.category_name, ',', policy_row.title),
    'INDEXED',
    0
FROM employment_policy policy_row
JOIN policy_category category_row ON category_row.id = policy_row.category_id
WHERE policy_row.data_source = 'DEMO'
  AND policy_row.deleted = 0
  AND CHAR_LENGTH(policy_row.content) > 0
  AND NOT EXISTS (
      SELECT 1 FROM policy_knowledge_chunk chunk_row
      WHERE chunk_row.policy_id = policy_row.id
        AND chunk_row.chunk_no = 1
  );

INSERT INTO policy_knowledge_chunk (policy_id, chunk_no, content, keywords, index_status, deleted)
SELECT
    policy_row.id,
    2,
    SUBSTRING(policy_row.content, 261),
    CONCAT(category_row.category_name, ',', policy_row.title),
    'INDEXED',
    0
FROM employment_policy policy_row
JOIN policy_category category_row ON category_row.id = policy_row.category_id
WHERE policy_row.data_source = 'DEMO'
  AND policy_row.deleted = 0
  AND CHAR_LENGTH(policy_row.content) > 260
  AND NOT EXISTS (
      SELECT 1 FROM policy_knowledge_chunk chunk_row
      WHERE chunk_row.policy_id = policy_row.id
        AND chunk_row.chunk_no = 2
  );

-- ---------------------------------------------------------------
-- 10. 演示就业记录（240 条，student_id 900001 至 900240）
--     全部标记 is_demo = 1，仅用于看板演示，不代表真实就业统计。
-- ---------------------------------------------------------------
INSERT INTO student_employment_record (
    student_id, employment_status, employment_type, company_id,
    industry, salary_amount, statistics_date, verification_status, is_demo, deleted
)
WITH RECURSIVE demo_sequence (n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM demo_sequence WHERE n < 240
)
SELECT
    900000 + seq.n,
    CASE seq.n % 10
        WHEN 0 THEN 'UNEMPLOYED'
        WHEN 1 THEN 'FURTHER_STUDY'
        WHEN 2 THEN 'FLEXIBLE'
        WHEN 3 THEN 'ENTREPRENEUR'
        ELSE 'EMPLOYED'
    END,
    CASE
        WHEN seq.n % 10 IN (0, 1) THEN 'NONE'
        WHEN seq.n % 10 = 2 THEN 'FLEXIBLE'
        WHEN seq.n % 10 = 3 THEN 'SELF_EMPLOYED'
        WHEN seq.n % 3 = 0 THEN 'FULL_TIME'
        WHEN seq.n % 3 = 1 THEN 'CONTRACT'
        ELSE 'INTERNSHIP'
    END,
    NULL,
    CASE
        WHEN seq.n % 10 IN (0, 1) THEN NULL
        ELSE ELT(
            (seq.n % 8) + 1,
            '互联网与软件', '制造业', '金融业', '教育培训',
            '医疗健康', '建筑与房地产', '文化传媒', '公共管理与服务'
        )
    END,
    CASE
        WHEN seq.n % 10 IN (0, 1) THEN NULL
        WHEN seq.n % 10 = 3 THEN 12000 + (seq.n % 6) * 1000
        ELSE 6000 + (seq.n % 15) * 500
    END,
    DATE_SUB('2026-12-01', INTERVAL (seq.n % 165) DAY),
    CASE WHEN seq.n % 5 = 0 THEN 'PENDING' ELSE 'VERIFIED' END,
    1,
    0
FROM demo_sequence seq
WHERE NOT EXISTS (
    SELECT 1 FROM student_employment_record record_row WHERE record_row.is_demo = 1
);
