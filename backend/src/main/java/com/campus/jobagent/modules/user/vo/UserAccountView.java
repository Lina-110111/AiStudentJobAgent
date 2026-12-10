package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;

public record UserAccountView(
        Long userId,
        String username,
        String realName,
        String phone,
        String email,
        LocalDateTime emailVerifiedAt,
        Integer status,
        boolean mustChangePassword
) {
}
