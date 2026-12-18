package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;
import java.util.List;

public record UserInvitationView(
        Long userId,
        String username,
        List<String> roleCodes,
        String invitationToken,
        LocalDateTime expiresAt
) {
    public UserInvitationView {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
    }
}
