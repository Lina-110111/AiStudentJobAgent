-- ============================================================
-- 30-demo-companies.sql
-- 用途：补充演示企业数据，供岗位与实习选择企业；并将演示 HR（hr_demo）
--       归属到全部演示企业，保证学生选择任一演示企业提交实习申请后，
--       HR 待办都能按企业范围看到并审批
-- 前置：已执行 02-create-tables.sql、03-init-basic-data.sql；
--       HR 归属段依赖 17-demo-accounts.sql 已创建 hr_demo（账号未建时
--       该段子查询为空、不写入，不影响企业插入）
-- 环境：仅限本地开发与课堂演示，禁止用于生产环境
-- 注意：本脚本可重复执行（企业按 company_code、归属按唯一键幂等）
--       原“演示企业”保留，因已有岗位与实习申请引用其 company_id
-- ============================================================

USE ai_student_job_agent;

INSERT INTO company (company_code, company_name, industry, address, description, status, deleted)
VALUES
    ('DEMO_COMPANY', '演示企业', '演示行业', NULL, '仅用于本地初始化演示', 1, 0),
    ('CF_TECH_001', '深圳云启科技有限公司', '互联网/软件', '广东省深圳市南山区科技园', '企业级云服务与人工智能应用研发', 1, 0),
    ('CF_TECH_002', '杭州明途网络技术有限公司', '互联网/软件', '浙江省杭州市西湖区文三路', '面向校园的数字化招聘平台服务商', 1, 0),
    ('CF_FIN_001', '上海恒信金融服务有限公司', '金融/保险', '上海市浦东新区陆家嘴', '金融数据处理与风控系统建设', 1, 0),
    ('CF_MFG_001', '苏州精工智能制造有限公司', '智能制造', '江苏省苏州市工业园区', '工业自动化产线与设备运维', 1, 0),
    ('CF_EDU_001', '北京博学教育科技有限公司', '教育培训', '北京市海淀区中关村', '在线教育内容与教学系统开发', 1, 0),
    ('CF_MED_001', '广州仁和医疗科技有限公司', '医疗健康', '广东省广州市黄埔区科学城', '医疗信息系统与健康数据平台', 1, 0),
    ('CF_LOG_001', '宁波迅达供应链管理有限公司', '物流/供应链', '浙江省宁波市北仑区', '仓储物流调度与供应链数字化', 1, 0),
    ('CF_ENG_001', '成都筑远建筑设计有限公司', '建筑设计', '四川省成都市高新区', '建筑工程设计与BIM技术应用', 1, 0),
    ('CF_NET_001', '武汉光联通信技术有限公司', '通信/网络', '湖北省武汉市东湖高新区', '通信网络设备与运维支撑', 1, 0),
    ('CF_GAME_001', '厦门像素互动娱乐有限公司', '游戏/文创', '福建省厦门市思明区软件园', '移动游戏研发与美术设计', 1, 0),
    ('CF_TECH_003', '腾讯科技（深圳）有限公司', '互联网/软件', '广东省深圳市南山区腾讯滨海大厦', '互联网综合服务与社交平台', 1, 0),
    ('CF_TECH_004', '华为技术有限公司', '通信/硬件', '广东省深圳市龙岗区坂田华为基地', '通信设备与智能终端研发', 1, 0),
    ('CF_TECH_005', '阿里巴巴（中国）有限公司', '互联网/电商', '浙江省杭州市余杭区文一西路', '电子商务与云计算服务', 1, 0),
    ('CF_TECH_006', '北京字节跳动科技有限公司', '互联网/内容', '北京市海淀区中关村东路', '内容分发与短视频平台', 1, 0)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    industry     = VALUES(industry),
    address      = VALUES(address),
    description  = VALUES(description),
    status       = 1,
    deleted      = 0;

-- 演示 HR 企业归属：将 hr_demo 绑定到上述全部演示企业。
-- 按 company_code 关联，不依赖固定自增 ID；唯一键 (company_id, user_id) 幂等。
-- 若 hr_demo 尚未创建（未执行 17-demo-accounts.sql），子查询为空、不写入。
INSERT INTO company_user (company_id, user_id, position_name, status, deleted)
SELECT c.id, user_row.id, '招聘专员', 1, 0
FROM company c
CROSS JOIN sys_user user_row
WHERE user_row.username = 'hr_demo'
  AND user_row.deleted = 0
  AND c.deleted = 0
  AND c.company_code IN (
      'DEMO_COMPANY',
      'CF_TECH_001', 'CF_TECH_002', 'CF_FIN_001', 'CF_MFG_001',
      'CF_EDU_001', 'CF_MED_001', 'CF_LOG_001', 'CF_ENG_001',
      'CF_NET_001', 'CF_GAME_001', 'CF_TECH_003', 'CF_TECH_004',
      'CF_TECH_005', 'CF_TECH_006'
  )
ON DUPLICATE KEY UPDATE
    position_name = VALUES(position_name),
    status        = 1,
    deleted       = 0;

-- 执行后请清理岗位模块的企业下拉缓存（30 分钟 TTL），或等待其自然过期
-- Redis 键：jobagent:job:companies
