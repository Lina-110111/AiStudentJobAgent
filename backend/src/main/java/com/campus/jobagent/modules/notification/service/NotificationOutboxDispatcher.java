/*
 * 【实时通信与消息队列模块】Outbox 定时投递器
 * 功能：定时把数据库中的待发通知可靠地投递到 Kafka。
 * 逻辑：定时扫描可投递记录 → claim 抢占租约 → 同步等待 Broker ack → 成功置 SENT；失败按指数退避重排 next_retry_at，超过 max_retries 置 FAILED；单线程顺序发送且失败即中断本批，避免同一分区内后发消息越过前一条。
 */
package com.campus.jobagent.modules.notification.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;
import com.campus.jobagent.modules.notification.mapper.NotificationOutboxMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Outbox 模式的核心：先把通知和业务数据写在同一个数据库事务里，
 * 再由本调度器异步投递到 Kafka，保证「业务成功 ≠ 消息丢失」。
 *
 * <p>可靠性手段：</p>
 * <ul>
 *   <li>租约抢占：多实例同时跑时，只有抢到租约的实例能投递这条消息；</li>
 *   <li>同步等待 Broker ack 才标记 SENT，未确认就按失败处理；</li>
 *   <li>指数退避重试，超过最大次数置 FAILED，进入死信管理；</li>
 *   <li>同批顺序发送、失败即停，保证分区内消息顺序。</li>
 * </ul>
 */
@Component
public class NotificationOutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationOutboxDispatcher.class);

    private final NotificationOutboxMapper outboxMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String instanceId;
    private final int batchSize;
    private final int maxRetries;
    private final long sendTimeoutSeconds;
    private final long leaseSeconds;
    private final long retryBaseSeconds;
    private final long retryMaxSeconds;

    public NotificationOutboxDispatcher(
            NotificationOutboxMapper outboxMapper,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${app.instance-id:local}") String instanceId,
            @Value("${app.notification.outbox.batch-size:50}") int batchSize,
            @Value("${app.notification.outbox.max-retries:5}") int maxRetries,
            @Value("${app.notification.outbox.send-timeout-seconds:10}") long sendTimeoutSeconds,
            @Value("${app.notification.outbox.lease-seconds:60}") long leaseSeconds,
            @Value("${app.notification.outbox.retry-base-seconds:2}") long retryBaseSeconds,
            @Value("${app.notification.outbox.retry-max-seconds:300}") long retryMaxSeconds) {
        this.outboxMapper = outboxMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.instanceId = instanceId;
        this.batchSize = batchSize;
        this.maxRetries = maxRetries;
        this.sendTimeoutSeconds = sendTimeoutSeconds;
        this.leaseSeconds = leaseSeconds;
        this.retryBaseSeconds = retryBaseSeconds;
        this.retryMaxSeconds = retryMaxSeconds;
    }

    /**
     * 定时入口：默认每 1 秒扫描一次待发消息。
     */
    @Scheduled(fixedDelayString = "${app.notification.outbox.poll-interval-ms:1000}",
            initialDelayString = "${app.notification.outbox.initial-delay-ms:2000}")
    public void run() {
        dispatchPending();
    }

    /**
     * 单线程按 Outbox ID 顺序投递；发送失败时停止本批，避免同一分区后发的消息越过前一条。
     *
     * <p>claim 是带租约的条件更新：抢不到（返回 0）说明其它实例正在投递，直接跳过。</p>
     *
     * @return 本批成功投递的消息数
     */
    public int dispatchPending() {
        LocalDateTime now = LocalDateTime.now();
        List<NotificationOutbox> items = outboxMapper.selectDispatchable(now, batchSize);
        int sent = 0;
        for (NotificationOutbox item : items) {
            LocalDateTime claimTime = LocalDateTime.now();
            int claimed = outboxMapper.claim(item.getId(), claimTime,
                    claimTime.plusSeconds(leaseSeconds), instanceId);
            if (claimed == 0) {
                continue;
            }
            DispatchResult result = dispatchOne(item);
            if (result == DispatchResult.SENT) {
                sent++;
            } else {
                break;
            }
        }
        return sent;
    }

    /**
     * 投递单条消息：等待 Broker 确认后置 SENT；异常则按重试次数决定退回 PENDING 或置 FAILED。
     *
     * <p>状态更新带 status=SENDING 和 publisherId=instanceId 条件，
     * 防止覆盖其它实例或后续重试产生的新状态。</p>
     *
     * @param item 已抢到租约的 Outbox 记录
     * @return 投递结果：成功、待重试或彻底失败
     */
    private DispatchResult dispatchOne(NotificationOutbox item) {
        try {
            SendResult<String, String> result = kafkaTemplate
                    .send(item.getTopic(), item.getPartitionKey(), item.getPayload())
                    .get(sendTimeoutSeconds, TimeUnit.SECONDS);
            LocalDateTime sentAt = LocalDateTime.now();
            outboxMapper.update(null, Wrappers.<NotificationOutbox>lambdaUpdate()
                    .eq(NotificationOutbox::getId, item.getId())
                    .eq(NotificationOutbox::getStatus, OutboxStatus.SENDING)
                    .eq(NotificationOutbox::getPublisherId, instanceId)
                    .set(NotificationOutbox::getStatus, OutboxStatus.SENT)
                    .set(NotificationOutbox::getSentAt, sentAt)
                    .set(NotificationOutbox::getLeaseUntil, null)
                    .set(NotificationOutbox::getLastError, null));
            log.info("Notification broker ack received: eventId={}, topic={}, partition={}, offset={}",
                    item.getEventId(), result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
            return DispatchResult.SENT;
        } catch (Exception ex) {
            int retryCount = (item.getRetryCount() == null ? 0 : item.getRetryCount()) + 1;
            boolean exhausted = retryCount >= maxRetries;
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime nextRetryAt = exhausted ? null : now.plusSeconds(retryDelaySeconds(retryCount));
            outboxMapper.update(null, Wrappers.<NotificationOutbox>lambdaUpdate()
                    .eq(NotificationOutbox::getId, item.getId())
                    .eq(NotificationOutbox::getStatus, OutboxStatus.SENDING)
                    .eq(NotificationOutbox::getPublisherId, instanceId)
                    .set(NotificationOutbox::getStatus,
                            exhausted ? OutboxStatus.FAILED : OutboxStatus.PENDING)
                    .set(NotificationOutbox::getRetryCount, retryCount)
                    .set(NotificationOutbox::getNextRetryAt, nextRetryAt)
                    .set(NotificationOutbox::getLeaseUntil, null)
                    .set(NotificationOutbox::getLastError, errorMessage(ex)));
            log.warn("Notification publish failed: eventId={}, retryCount={}, exhausted={}",
                    item.getEventId(), retryCount, exhausted, ex);
            return exhausted ? DispatchResult.FAILED : DispatchResult.RETRY;
        }
    }

    /**
     * 计算指数退避间隔：2s、4s、8s……，封顶 300 秒，避免故障期间高频打满 Broker。
     *
     * @param retryCount 当前第几次重试
     * @return 距离下次重试的秒数
     */
    private long retryDelaySeconds(int retryCount) {
        int exponent = Math.min(Math.max(retryCount - 1, 0), 20);
        long delay = retryBaseSeconds * (1L << exponent);
        return Math.min(delay, retryMaxSeconds);
    }

    /** 提取根因并截断到 1000 字符，便于在死信列表中展示 */
    private String errorMessage(Exception ex) {
        Throwable cause = ex.getCause() == null ? ex : ex.getCause();
        String message = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }

    /** 单次投递的三种结果 */
    private enum DispatchResult {
        SENT,
        RETRY,
        FAILED
    }
}
