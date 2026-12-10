package com.campus.jobagent.modules.user.vo;

import java.time.LocalDateTime;
import java.util.List;

public record UserListItemView(
        Long userId,
        String username,
        String realName,
        String phone,
        String email,
        Integer status,
        LocalDateTime createdAt,
        List<RoleSummaryView> roles
) {

    public UserListItemView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
