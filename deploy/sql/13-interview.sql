USE ai_student_job_agent;

-- AI 面试训练模块建表脚本（成员5 / feature/ai-interview）。
-- 执行前提：已按顺序执行 01–05（基础结构与权限框架）。
-- 本脚本只新增面试训练相关表，不修改任何公共表结构；权限种子在 14-interview-permissions.sql。
-- 可重复执行：建表使用 IF NOT EXISTS。
-- 编号说明：06–07 政策、08–09 岗位、10–12 实习，本模块顺延为 13、14，最终以组长统一编号为准。

-- ============================================================
-- 一、面试训练场次
-- ============================================================

CREATE TABLE IF NOT EXISTS interview_session (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '训练学生用户ID',
    scene_type VARCHAR(20) NOT NULL COMMENT '面试场景：TECH 技术岗 / MANAGEMENT 管理岗 / COMPREHENSIVE 综合素质',
    position VARCHAR(150) NULL COMMENT '目标岗位名称，可为空',
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS' COMMENT 'IN_PROGRESS 进行中 / FINISHED 已完成 / ABORTED 已终止',
    question_count INT NOT NULL DEFAULT 0 COMMENT '本次训练题目数量',
    started_at DATETIME NULL COMMENT '训练开始时间',
    finished_at DATETIME NULL COMMENT '训练结束时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    KEY idx_interview_session_user (user_id, status),
    KEY idx_interview_session_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI面试训练场次表';

-- ============================================================
-- 二、面试问题
-- ============================================================

CREATE TABLE IF NOT EXISTS interview_question (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id BIGINT NOT NULL COMMENT '所属训练场次ID',
    question_content TEXT NOT NULL COMMENT '面试问题内容',
    question_order INT NOT NULL COMMENT '题目序号，从1开始',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_question_order (session_id, question_order),
    KEY idx_interview_question_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI面试问题表';

-- ============================================================
-- 三、学生回答
-- ============================================================

CREATE TABLE IF NOT EXISTS interview_answer (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id BIGINT NOT NULL COMMENT '所属训练场次ID',
    question_id BIGINT NOT NULL COMMENT '对应问题ID',
    user_id BIGINT NOT NULL COMMENT '作答学生用户ID',
    answer_content TEXT NOT NULL COMMENT '作答内容',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_answer_question (question_id, user_id),
    KEY idx_interview_answer_session (session_id),
    KEY idx_interview_answer_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI面试回答表';

-- ============================================================
-- 四、回答评分报告
-- ============================================================

CREATE TABLE IF NOT EXISTS interview_evaluation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id BIGINT NOT NULL COMMENT '所属训练场次ID',
    answer_id BIGINT NOT NULL COMMENT '对应回答ID',
    logic_score DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '逻辑性得分，0-100',
    completeness_score DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '完整性得分，0-100',
    expression_score DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '表达力得分，0-100',
    total_score DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '综合得分，0-100',
    evaluation TEXT NULL COMMENT '评价理由',
    suggestions TEXT NULL COMMENT '改进建议',
    source_type VARCHAR(16) NOT NULL DEFAULT 'AI' COMMENT 'AI 大模型 / RULE 规则降级 / HYBRID 混合',
    model_name VARCHAR(100) NULL COMMENT '实际使用的模型名称，降级时为空',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_evaluation_answer (answer_id),
    KEY idx_interview_evaluation_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI面试评分报告表';
