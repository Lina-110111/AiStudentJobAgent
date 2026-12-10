package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record UserProfileView(
        UserAccountView user,
        List<RoleSummaryView> roles,
        StudentProfileDetailView studentProfile
) {

    public UserProfileView {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
