package com.campus.jobagent.modules.auth.vo;

import java.util.List;

public record LoginResultView(
        String accessToken,
        String tokenType,
        long expiresIn,
        LoginUserView user,
        List<String> roles
) {

    public LoginResultView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
