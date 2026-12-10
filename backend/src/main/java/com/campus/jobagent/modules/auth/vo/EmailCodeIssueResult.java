package com.campus.jobagent.modules.auth.vo;

import java.time.LocalDateTime;

public record EmailCodeIssueResult(
        Long emailCodeId,
        LocalDateTime expiresAt,
        long resendAfterSeconds
) {
}
