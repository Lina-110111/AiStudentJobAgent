package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;

public record OperationLogView(
        Long id,
        Long operatorUserId,
        String operationType,
        String targetType,
        Long targetId,
        String detailJson,
        String ipAddress,
        String userAgent,
        LocalDateTime createdAt
) {
}
