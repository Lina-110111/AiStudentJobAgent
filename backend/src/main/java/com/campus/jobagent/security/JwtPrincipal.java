package com.campus.jobagent.security;

import java.util.List;

public record JwtPrincipal(
        Long userId,
        String username,
        String roleCode,
        List<String> roleCodes,
        String jti
) {

    public JwtPrincipal {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
    }
}
