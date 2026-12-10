package com.campus.jobagent.modules.auth.vo;

import java.util.List;

public record RegisterResultView(
        Long userId,
        String username,
        String email,
        List<String> roles,
        boolean emailVerified
) {

    public RegisterResultView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
