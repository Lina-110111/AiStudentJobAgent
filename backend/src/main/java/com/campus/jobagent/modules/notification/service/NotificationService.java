/*
 * 【实时通信与消息队列模块】通知领域服务
 * 功能：创建通知，并提供列表、未读数、待补发列表、ACK、已读、运维统计与失败重投等能力。
 * 逻辑：create 与调用方业务处于同一事务，同时写 notification_message 和 notification_outbox（事务性 Outbox 模式）；真正发 Kafka 由调度器异步完成，Broker 故障不会阻断业务提交。
 */
package com.campus.jobagent.modules.notification.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.notification.entity.NotificationMessage;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;
import com.campus.jobagent.modules.notification.mapper.NotificationMessageMapper;
import com.campus.jobagent.modules.notification.mapper.NotificationOutboxMapper;
import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.modules.notification.vo.NotificationOpsStatusView;
import com.campus.jobagent.modules.notification.vo.NotificationView;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationMessageMapper messageMapper;
    private final NotificationOutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;
    private final String topic;

    public NotificationService(
            NotificationMessageMapper messageMapper,
            NotificationOutboxMapper outboxMapper,
            ObjectMapper objectMapper,
            @Value("${app.notification.kafka.topic:jobagent.notification}") String topic) {
        this.messageMapper = messageMapper;
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    /**
     * 与调用方业务处于同一事务：通知和 Outbox 要么同时提交，要么同时回滚。
     * Kafka 的实际发送由调度器异步完成，Broker 故障不会阻断业务请求。
     */
    @Transactional
    public String create(Long recipientId, String notificationType, String title, String content,
                         String bizType, Object bizId) {
        String eventId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        String businessId = bizId == null ? null : String.valueOf(bizId);
        NotificationEvent event = new NotificationEvent(eventId, recipientId, notificationType,
                title, content, bizType, businessId, now);

        NotificationMessage message = new NotificationMessage();
        message.setEventId(eventId);
        message.setRecipientId(recipientId);
        message.setNotificationType(notificationType);
        message.setTitle(title);
        message.setContent(content);
        message.setBizType(bizType);
        message.setBizId(businessId);
        message.setCreatedAt(now);
        messageMapper.insert(message);

        NotificationOutbox outbox = new NotificationOutbox();
        outbox.setEventId(eventId);
        outbox.setTopic(topic);
        outbox.setPartitionKey(String.valueOf(recipientId));
        outbox.setPayload(serialize(event));
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setRetryCount(0);
        outbox.setNextRetryAt(now);
        outbox.setCreatedAt(now);
        outboxMapper.insert(outbox);
        return eventId;
    }

    /** 当前登录用户的通知分页：onlyUnread=true 时只查 read_at 为空的记录，按创建时间倒序。 */
    @Transactional(readOnly = true)
    public PageResult<NotificationView> page(long page, long size, boolean onlyUnread,
                                             JwtPrincipal principal) {
        long current = Math.max(1, page);
        long pageSize = Math.min(200, Math.max(1, size));
        var query = Wrappers.<NotificationMessage>lambdaQuery()
                .eq(NotificationMessage::getRecipientId, principal.userId())
                .orderByDesc(NotificationMessage::getCreatedAt)
                .orderByDesc(NotificationMessage::getId);
        if (onlyUnread) {
            query.isNull(NotificationMessage::getReadAt);
        }
        Page<NotificationMessage> result = messageMapper.selectPage(new Page<>(current, pageSize), query);
        List<NotificationView> records = result.getRecords().stream().map(this::toView).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 未读数：read_at 为空即未读，供顶栏红点使用。 */
    @Transactional(readOnly = true)
    public long unreadCount(JwtPrincipal principal) {
        Long count = messageMapper.selectCount(Wrappers.<NotificationMessage>lambdaQuery()
                .eq(NotificationMessage::getRecipientId, principal.userId())
                .isNull(NotificationMessage::getReadAt));
        return count == null ? 0 : count;
    }

    /** 待补发列表：delivered_at 为空说明客户端还没确认收到，WebSocket 重连后按时间顺序补发。 */
    @Transactional(readOnly = true)
    public List<NotificationEvent> listPendingDelivery(Long recipientId, int limit) {
        int safeLimit = Math.min(200, Math.max(1, limit));
        return messageMapper.selectList(Wrappers.<NotificationMessage>lambdaQuery()
                        .eq(NotificationMessage::getRecipientId, recipientId)
                        .isNull(NotificationMessage::getDeliveredAt)
                        .orderByAsc(NotificationMessage::getCreatedAt)
                        .orderByAsc(NotificationMessage::getId)
                        .last("LIMIT " + safeLimit))
                .stream()
                .map(this::toEvent)
                .toList();
    }

    /** 客户端 ACK：写入 delivered_at 表示已送达；rows=0 时再查归属，用于区分“已确认过”和“通知不存在”。 */
    @Transactional
    public void acknowledge(String eventId, Long recipientId) {
        int rows = messageMapper.update(null, Wrappers.<NotificationMessage>lambdaUpdate()
                .eq(NotificationMessage::getEventId, eventId)
                .eq(NotificationMessage::getRecipientId, recipientId)
                .isNull(NotificationMessage::getDeliveredAt)
                .set(NotificationMessage::getDeliveredAt, LocalDateTime.now()));
        if (rows == 0) {
            requireOwned(eventId, recipientId);
        }
    }

    /** 标记单条已读：只更新 read_at 为空的记录，重复调用是幂等的。 */
    @Transactional
    public void markRead(String eventId, JwtPrincipal principal) {
        int rows = messageMapper.update(null, Wrappers.<NotificationMessage>lambdaUpdate()
                .eq(NotificationMessage::getEventId, eventId)
                .eq(NotificationMessage::getRecipientId, principal.userId())
                .isNull(NotificationMessage::getReadAt)
                .set(NotificationMessage::getReadAt, LocalDateTime.now()));
        if (rows == 0) {
            requireOwned(eventId, principal.userId());
        }
    }

    /** 一键全部已读：返回本次实际更新的条数。 */
    @Transactional
    public int markAllRead(JwtPrincipal principal) {
        return messageMapper.update(null, Wrappers.<NotificationMessage>lambdaUpdate()
                .eq(NotificationMessage::getRecipientId, principal.userId())
                .isNull(NotificationMessage::getReadAt)
                .set(NotificationMessage::getReadAt, LocalDateTime.now()));
    }

    /** 运维视角：统计 Outbox 各状态数量并找出最早的未发送记录，用来判断消息是否积压。 */
    @Transactional(readOnly = true)
    public NotificationOpsStatusView opsStatus() {
        long pending = countOutbox(OutboxStatus.PENDING);
        long sending = countOutbox(OutboxStatus.SENDING);
        long failed = countOutbox(OutboxStatus.FAILED);
        NotificationOutbox oldest = outboxMapper.selectOne(Wrappers.<NotificationOutbox>lambdaQuery()
                .in(NotificationOutbox::getStatus, OutboxStatus.PENDING, OutboxStatus.SENDING)
                .orderByAsc(NotificationOutbox::getCreatedAt)
                .orderByAsc(NotificationOutbox::getId)
                .last("LIMIT 1"));
        return new NotificationOpsStatusView(pending, sending, failed,
                oldest == null ? null : oldest.getCreatedAt());
    }

    /** 失败重投：把 FAILED 的记录重置为 PENDING（清空重试次数、租约与错误信息），交给调度器重新发送。 */
    @Transactional
    public int retryFailed(int limit) {
        int safeLimit = Math.min(200, Math.max(1, limit));
        List<NotificationOutbox> failed = outboxMapper.selectList(Wrappers.<NotificationOutbox>lambdaQuery()
                .eq(NotificationOutbox::getStatus, OutboxStatus.FAILED)
                .orderByAsc(NotificationOutbox::getId)
                .last("LIMIT " + safeLimit));
        int recovered = 0;
        for (NotificationOutbox item : failed) {
            recovered += outboxMapper.update(null, Wrappers.<NotificationOutbox>lambdaUpdate()
                    .eq(NotificationOutbox::getId, item.getId())
                    .eq(NotificationOutbox::getStatus, OutboxStatus.FAILED)
                    .set(NotificationOutbox::getStatus, OutboxStatus.PENDING)
                    .set(NotificationOutbox::getRetryCount, 0)
                    .set(NotificationOutbox::getNextRetryAt, LocalDateTime.now())
                    .set(NotificationOutbox::getLeaseUntil, null)
                    .set(NotificationOutbox::getPublisherId, null)
                    .set(NotificationOutbox::getLastError, null));
        }
        return recovered;
    }

    private long countOutbox(OutboxStatus status) {
        Long count = outboxMapper.selectCount(Wrappers.<NotificationOutbox>lambdaQuery()
                .eq(NotificationOutbox::getStatus, status));
        return count == null ? 0 : count;
    }

    private void requireOwned(String eventId, Long recipientId) {
        NotificationMessage owned = messageMapper.selectOne(Wrappers.<NotificationMessage>lambdaQuery()
                .eq(NotificationMessage::getEventId, eventId)
                .eq(NotificationMessage::getRecipientId, recipientId)
                .last("LIMIT 1"));
        if (owned == null) {
            throw new BizException(ResultCode.NOT_FOUND, "通知不存在");
        }
    }

    private String serialize(NotificationEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("通知消息序列化失败", ex);
        }
    }

    private NotificationView toView(NotificationMessage message) {
        return new NotificationView(message.getId(), message.getEventId(), message.getNotificationType(),
                message.getTitle(), message.getContent(), message.getBizType(), message.getBizId(),
                message.getDeliveredAt(), message.getReadAt(), message.getCreatedAt());
    }

    private NotificationEvent toEvent(NotificationMessage message) {
        return new NotificationEvent(message.getEventId(), message.getRecipientId(),
                message.getNotificationType(), message.getTitle(), message.getContent(),
                message.getBizType(), message.getBizId(), message.getCreatedAt());
    }
}
