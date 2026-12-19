package com.campus.jobagent.modules.behavior.push;

import com.campus.jobagent.modules.behavior.mapper.RealtimeStatsMapper;
import com.campus.jobagent.modules.behavior.service.RealtimeScreenService;
import com.campus.jobagent.modules.behavior.vo.RealtimeSnapshotView;
import com.campus.jobagent.modules.notification.websocket.NotificationWebSocketRegistry;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 大屏实时推送调度器。
 * <p>
 * 行为特征被 Kafka 消费者（或降级链路）计算后设置脏标记；
 * 本调度器每 3 秒最多聚合一次，按 DataScope 逐个生成快照，
 * 复用通知模块的 {@link NotificationWebSocketRegistry} 与 /ws/notifications 连接，
 * 发送 type=DASHBOARD_SNAPSHOT 的自定义消息（通知侧会忽略未知类型）。
 * 离线用户 sendToUser 返回 0，不影响其下次通过 REST 获取快照。
 */
@Component
public class DashboardPushScheduler {

    private static final Logger log = LoggerFactory.getLogger(DashboardPushScheduler.class);

    private final DashboardPushState pushState;
    private final RealtimeStatsMapper statsMapper;
    private final RealtimeScreenService screenService;
    private final NotificationWebSocketRegistry webSocketRegistry;
    private final ObjectMapper objectMapper;

    public DashboardPushScheduler(
            DashboardPushState pushState,
            RealtimeStatsMapper statsMapper,
            RealtimeScreenService screenService,
            NotificationWebSocketRegistry webSocketRegistry,
            ObjectMapper objectMapper) {
        this.pushState = pushState;
        this.statsMapper = statsMapper;
        this.screenService = screenService;
        this.webSocketRegistry = webSocketRegistry;
        this.objectMapper = objectMapper;
    }

    @Scheduled(
            fixedDelayString = "${app.behavior.dashboard.push-delay-ms:3000}",
            initialDelayString = "${app.behavior.dashboard.push-initial-delay-ms:8000}")
    public void pushIfDirty() {
        if (!pushState.consumeDirty()) {
            return;
        }

        List<Long> recipientIds;
        try {
            recipientIds = statsMapper.selectDashboardRecipientIds();
        } catch (Exception ex) {
            log.warn("查询大屏推送接收人失败，下一周期重试: {}", ex.getMessage());
            pushState.markDirty();
            return;
        }

        for (Long userId : recipientIds) {
            try {
                RealtimeSnapshotView snapshot = screenService.snapshot(userId);
                String payload = envelope(snapshot);
                int sessions = webSocketRegistry.sendToUser(userId, payload);
                if (sessions > 0) {
                    log.debug("大屏快照已推送: userId={}, sessions={}", userId, sessions);
                }
            } catch (Exception ex) {
                // 单个接收人失败不影响其他角色推送。
                log.debug("大屏快照推送失败: userId={}, err={}", userId, ex.getMessage());
            }
        }
    }

    private String envelope(RealtimeSnapshotView snapshot) throws JsonProcessingException {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("type", "DASHBOARD_SNAPSHOT");
        node.put("pushedAt", LocalDateTime.now().toString());
        node.set("data", objectMapper.valueToTree(snapshot));
        return objectMapper.writeValueAsString(node);
    }
}
