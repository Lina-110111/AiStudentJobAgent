package com.campus.jobagent.modules.notification.vo;

import java.time.LocalDateTime;

public record NotificationOpsStatusView(
        long pendingCount,
        long sendingCount,
        long failedCount,
        LocalDateTime oldestPendingAt
) {
}
