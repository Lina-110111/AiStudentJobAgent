-- 实时通信与消息队列（成员5）：持久化通知、事务 Outbox、实例级消费去重
-- 执行：mysql --database=ai_student_job_agent < deploy/sql/25-realtime-notification.sql
USE ai_student_job_agent;

CREATE TABLE IF NOT EXISTS notification_message (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    event_id VARCHAR(36) NOT NULL COMMENT '全局事件ID，Kafka与WebSocket共用',
    recipient_id BIGINT NOT NULL COMMENT '接收用户ID，同时作为Kafka分区键',
    notification_type VARCHAR(50) NOT NULL COMMENT '通知类型',
    title VARCHAR(150) NOT NULL COMMENT '标题',
    content VARCHAR(2000) NOT NULL COMMENT '正文',
    biz_type VARCHAR(30) NULL COMMENT '业务类型：INTERNSHIP/INTERVIEW',
    biz_id VARCHAR(64) NULL COMMENT '业务记录ID',
    delivered_at DATETIME NULL COMMENT '客户端WebSocket ACK时间',
    read_at DATETIME NULL COMMENT '已读时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_event (event_id),
    KEY idx_notification_recipient_page (recipient_id, created_at, id),
    KEY idx_notification_unread (recipient_id, read_at),
    KEY idx_notification_pending_delivery (recipient_id, delivered_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户通知与离线消息表';

CREATE TABLE IF NOT EXISTS notification_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键，投递顺序依据',
    event_id VARCHAR(36) NOT NULL COMMENT '全局事件ID',
    topic VARCHAR(150) NOT NULL COMMENT 'Kafka主题',
    partition_key VARCHAR(64) NOT NULL COMMENT '分区键=接收用户ID，保证同用户消息保序',
    payload JSON NOT NULL COMMENT '通知事件JSON',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENDING/SENT/FAILED',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '已重试次数',
    next_retry_at DATETIME NULL COMMENT '下次可投递时间，指数退避',
    lease_until DATETIME NULL COMMENT '发送租约到期时间，用于实例崩溃恢复',
    publisher_id VARCHAR(150) NULL COMMENT '当前发送实例',
    last_error VARCHAR(1000) NULL COMMENT '最近发送异常',
    sent_at DATETIME NULL COMMENT '收到Broker acks=all确认的时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_outbox_event (event_id),
    KEY idx_notification_outbox_poll (status, next_retry_at, id),
    KEY idx_notification_outbox_lease (status, lease_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通知事务Outbox与重试积压治理表';

CREATE TABLE IF NOT EXISTS notification_consume_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    consumer_name VARCHAR(150) NOT NULL COMMENT '实例级Kafka消费组名称',
    event_id VARCHAR(36) NOT NULL COMMENT '全局事件ID',
    consumed_at DATETIME NOT NULL COMMENT '消费时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_consumer_event (consumer_name, event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Kafka实例级消费幂等去重表';

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('menu.notification', '消息通知', 'MENU', '/notifications', NULL, 36, 'Bell', NULL, '实时通知与离线消息入口')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), sort_order = VALUES(sort_order),
                        icon = VALUES(icon), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('page.notification.center', '通知中心', 'PAGE', '/notifications',
        (SELECT id FROM (SELECT id FROM sys_permission WHERE code = 'menu.notification') AS p),
        10, NULL, NULL, 'WebSocket状态、通知列表与消息治理')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), parent_id = VALUES(parent_id),
                        sort_order = VALUES(sort_order), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.notification.use', '使用消息通知', 'API', '/api/v1/notifications/*', NULL, 1, NULL, NULL,
        '查询通知、签发短期WS票据、客户端确认与已读')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), description = VALUES(description);

INSERT INTO sys_permission (code, name, type, path, parent_id, sort_order, icon, method, description)
VALUES ('api.notification.ops', '消息队列治理', 'API', '/api/v1/notifications/ops/*', NULL, 2, NULL, NULL,
        '查看Outbox积压与失败状态、重新入队')
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), description = VALUES(description);

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r
JOIN sys_permission p ON p.code IN ('menu.notification', 'page.notification.center', 'api.notification.use')
WHERE r.role_code IN ('STUDENT', 'COUNSELOR', 'HR', 'COLLEGE_ADMIN')
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r
JOIN sys_permission p ON p.code = 'api.notification.ops'
WHERE r.role_code = 'COLLEGE_ADMIN'
ON DUPLICATE KEY UPDATE id = id;
