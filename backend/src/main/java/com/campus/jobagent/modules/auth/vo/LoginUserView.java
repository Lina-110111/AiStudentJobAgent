package com.campus.jobagent.modules.auth.vo;

public record LoginUserView(
        Long userId,
        String username,
        String realName,
        String email,
        boolean mustChangePassword
) {
}
