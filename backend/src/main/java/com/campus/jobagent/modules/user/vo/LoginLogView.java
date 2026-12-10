package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;

public record LoginLogView(
        Long id,
        Long userId,
        String result,
        String failureReason,
        String ipAddress,
        String userAgent,
        LocalDateTime createdAt
) {
}
