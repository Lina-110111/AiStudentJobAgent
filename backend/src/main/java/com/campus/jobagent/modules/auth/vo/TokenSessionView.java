package com.campus.jobagent.modules.auth.vo;

import java.time.LocalDateTime;

public record TokenSessionView(
        Long sessionId,
        Long userId,
        LocalDateTime issuedAt,
        LocalDateTime expiresAt,
        LocalDateTime revokedAt
) {
}
