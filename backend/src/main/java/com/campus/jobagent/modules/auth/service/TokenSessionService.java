package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.TokenSessionView;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenSessionService {

    Optional<TokenSessionView> findActiveByJtiHash(String jtiHash);

    TokenSessionView createSession(
            String jtiHash,
            Long userId,
            LocalDateTime issuedAt,
            LocalDateTime expiresAt,
            String clientIp,
            String userAgent);

    int revokeByJtiHash(
            String jtiHash,
            String reason,
            Long operatorUserId,
            String ipAddress,
            String userAgent);

    int revokeAllByUserId(
            Long userId,
            String reason,
            Long operatorUserId,
            String ipAddress,
            String userAgent);
}
