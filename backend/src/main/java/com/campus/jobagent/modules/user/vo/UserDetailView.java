package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;
import java.util.List;

public record UserDetailView(
        Long userId,
        String username,
        String realName,
        String phone,
        String email,
        LocalDateTime emailVerifiedAt,
        Integer status,
        boolean mustChangePassword,
        LocalDateTime createdAt,
        List<RoleSummaryView> roles,
        StudentProfileDetailView studentProfile,
        UserDataScopeView dataScope
) {

    public UserDetailView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
