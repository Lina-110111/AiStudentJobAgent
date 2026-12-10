package com.campus.jobagent.modules.auth.vo;

import java.time.LocalDateTime;

public record AuthCredentials(
        Long userId,
        String username,
        String passwordHash,
        String realName,
        String email,
        LocalDateTime emailVerifiedAt,
        Integer status,
        boolean mustChangePassword
) {

    @Override
    public String toString() {
        return "AuthCredentials[userId=" + userId
                + ", username=" + username
                + ", email=" + email
                + ", emailVerifiedAt=" + emailVerifiedAt
                + ", status=" + status
                + ", mustChangePassword=" + mustChangePassword
                + "]";
    }
}
