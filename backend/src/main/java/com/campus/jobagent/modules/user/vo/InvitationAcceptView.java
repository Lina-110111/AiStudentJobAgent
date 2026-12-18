package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record InvitationAcceptView(
        Long userId,
        String username,
        Integer status,
        List<String> roleCodes
) {
    public InvitationAcceptView {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
    }
}
