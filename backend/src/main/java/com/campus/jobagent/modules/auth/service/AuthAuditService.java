package com.campus.jobagent.modules.auth.service;

import java.util.Map;

public interface AuthAuditService {

    void record(
            Long operatorUserId,
            String operationType,
            String targetType,
            Long targetId,
            Map<String, Object> details,
            String ipAddress,
            String userAgent);
}
