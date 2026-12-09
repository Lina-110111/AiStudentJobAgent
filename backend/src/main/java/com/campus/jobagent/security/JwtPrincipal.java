package com.campus.jobagent.security;

public record JwtPrincipal(
        Long userId,
        String username,
        String roleCode
) {
}
