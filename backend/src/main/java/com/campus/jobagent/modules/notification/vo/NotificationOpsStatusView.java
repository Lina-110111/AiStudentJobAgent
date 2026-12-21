/*
 * 【实时通信与消息队列模块】通知运维状态视图
 * 功能：返回 Outbox 中 PENDING/SENDING/FAILED 的数量以及最早积压时间。
 * 逻辑：供管理员判断消息是否堆积，管理员页面据此决定是否调用失败重投接口。
 */
package com.campus.jobagent.modules.notification.vo;

import java.time.LocalDateTime;

public record NotificationOpsStatusView(
        long pendingCount,
        long sendingCount,
        long failedCount,
        LocalDateTime oldestPendingAt
) {
}
