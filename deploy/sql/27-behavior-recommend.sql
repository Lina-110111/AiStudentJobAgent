-- =====================================================================
-- 用户行为采集、实时兴趣特征与岗位推荐（成员6 · 第三阶段）
-- 编号：27（执行前提：01-26 已执行）
-- 说明：
--   1. 本脚本只新增成员6自己的 3 张表，不修改任何公共表结构、不修改已有权限。
--   2. user_behavior_event 为追加写的行为事件表；event_id 用于客户端重试/
--      消息重复场景下的幂等去重（唯一键 user_id + event_id）。
--   3. user_interest_feature 为实时增量计算出的兴趣特征（岗位类型/城市/关键词）。
--   4. job_recommendation 保存每次行为驱动推荐的结果快照与推荐理由，
--      便于解释推荐来源和统计推荐点击转化。
--   5. 岗位主数据仍归成员3的 job_post，本表只通过 job_id 做逻辑外键关联。
-- 可重复执行：CREATE TABLE IF NOT EXISTS，不会删除已有数据。
-- =====================================================================

USE ai_student_job_agent;

-- ---------------------------------------------------------------------
-- 1. 用户行为事件表（采集与存储）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_behavior_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    event_id        VARCHAR(64)  NOT NULL COMMENT '事件唯一ID（客户端或服务端生成，幂等去重）',
    user_id         BIGINT       NOT NULL COMMENT '行为用户ID，来自 JWT，禁止客户端指定',
    event_type      VARCHAR(40)  NOT NULL COMMENT '事件类型：PAGE_VIEW/VIEW_JOB/CLICK_JOB/SEARCH_JOB/APPLY_JOB/VIEW_POLICY 等',
    target_type     VARCHAR(30)  NULL COMMENT '行为对象类型：JOB/POLICY/PAGE 等',
    target_id       VARCHAR(64)  NULL COMMENT '行为对象ID（字符串兼容不同模块主键）',
    keyword         VARCHAR(200) NULL COMMENT '搜索关键词（SEARCH_JOB）',
    city            VARCHAR(50)  NULL COMMENT '岗位城市快照（岗位类事件）',
    job_type        VARCHAR(50)  NULL COMMENT '岗位类型快照（岗位类事件）',
    source          VARCHAR(40)  NULL COMMENT '来源：PAGE/RECOMMEND/SERVER_ASPECT/DEMO 等',
    session_id      VARCHAR(64)  NULL COMMENT '前端会话ID（仅用于串联同一次访问）',
    metadata        TEXT         NULL COMMENT '扩展属性，JSON 字符串',
    event_time      DATETIME     NOT NULL COMMENT '事件时间（以服务端接收时间为准，用于实时统计）',
    is_demo         TINYINT      NOT NULL DEFAULT 0 COMMENT '0真实数据 1演示种子数据',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_behavior_user_event (user_id, event_id),
    KEY idx_behavior_user_time (user_id, event_time),
    KEY idx_behavior_type_time (event_type, event_time),
    KEY idx_behavior_target (target_type, target_id),
    KEY idx_behavior_time (event_time),
    KEY idx_behavior_demo (is_demo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户行为事件表（追加写）';

-- ---------------------------------------------------------------------
-- 2. 用户实时兴趣特征表（增量计算结果，按维度+取值累积权重）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_interest_feature (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id         BIGINT       NOT NULL COMMENT '用户ID（sys_user.id）',
    feature_dim     VARCHAR(30)  NOT NULL COMMENT '特征维度：JOB_TYPE/CITY/KEYWORD/EVENT_TYPE',
    feature_value   VARCHAR(150) NOT NULL COMMENT '特征取值，如 实习/杭州/Vue',
    weight          DECIMAL(12,4) NOT NULL DEFAULT 0 COMMENT '累计兴趣权重（按事件类型权重累加）',
    event_count     INT          NOT NULL DEFAULT 0 COMMENT '贡献该特征的事件数',
    last_event_time DATETIME     NOT NULL COMMENT '最近一次贡献事件时间',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_dim_value (user_id, feature_dim, feature_value),
    KEY idx_feature_user_weight (user_id, feature_dim, weight)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户实时兴趣特征表';

-- ---------------------------------------------------------------------
-- 3. 行为驱动岗位推荐结果表（含推荐理由与批次号，可解释、可统计转化）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS job_recommendation (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id         BIGINT       NOT NULL COMMENT '被推荐学生用户ID',
    job_id          BIGINT       NOT NULL COMMENT '岗位ID，逻辑关联 job_post.id',
    score           DECIMAL(7,3) NOT NULL COMMENT '推荐分（0-100）',
    strategy        VARCHAR(32)  NOT NULL COMMENT '策略：PERSONALIZED（行为个性化）/POPULAR（冷启动热门兜底）',
    match_reasons   VARCHAR(1000) NULL COMMENT '推荐理由，JSON 数组字符串',
    feature_summary VARCHAR(1000) NULL COMMENT '本次使用的特征摘要（JSON 字符串）',
    batch_no        VARCHAR(40)  NOT NULL COMMENT '推荐批次号（同一次请求共享）',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生成时间',
    PRIMARY KEY (id),
    KEY idx_recommend_user_time (user_id, created_at),
    KEY idx_recommend_batch (batch_no),
    KEY idx_recommend_job (job_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='行为驱动岗位推荐结果快照';

-- ---------------------------------------------------------------------
-- 4. 行为特征消费幂等表
--    Kafka 至少一次投递 + 本地降级链路可能重复处理同一 event_id，
--    以 event_id 全局唯一保证特征权重不重复累加（不按消费组区分，
--    使 Kafka 消费与本地降级也共享同一幂等口径）。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS behavior_consume_log (
    event_id      VARCHAR(64)  NOT NULL COMMENT '行为事件ID（user_behavior_event.event_id）',
    consumer_name VARCHAR(100) NOT NULL COMMENT '首次完成处理的消费者/链路',
    consumed_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '处理时间',
    PRIMARY KEY (event_id),
    KEY idx_behavior_consumer (consumer_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='行为特征计算幂等记录';
