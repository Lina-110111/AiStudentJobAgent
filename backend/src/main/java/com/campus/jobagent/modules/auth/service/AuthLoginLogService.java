package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.enums.LoginFailureReason;

public interface AuthLoginLogService {

    void recordSuccess(
            Long userId,
            String account,
            String ipAddress,
            String userAgent);

    void recordFailure(
            Long userId,
            String account,
            LoginFailureReason reason,
            String ipAddress,
            String userAgent);
}
