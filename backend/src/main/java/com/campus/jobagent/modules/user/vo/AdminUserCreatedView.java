package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record AdminUserCreatedView(
        Long userId,
        String username,
        List<String> roleCodes,
        String temporaryPassword,
        boolean mustChangePassword
) {
    public AdminUserCreatedView {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
    }
}
