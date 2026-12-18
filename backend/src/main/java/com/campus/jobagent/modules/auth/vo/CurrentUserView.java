package com.campus.jobagent.modules.auth.vo;

import java.util.List;

public record CurrentUserView(
        LoginUserView user,
        boolean emailVerified,
        List<String> roles,
        List<String> permissions,
        List<String> menuPermissions,
        StudentProfileView studentProfile,
        List<MenuNodeView> menus
) {

    public CurrentUserView {
        roles = roles == null ? List.of() : List.copyOf(roles);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
        menuPermissions = menuPermissions == null ? List.of() : List.copyOf(menuPermissions);
        menus = menus == null ? List.of() : List.copyOf(menus);
    }

    public CurrentUserView(
            LoginUserView user,
            boolean emailVerified,
            List<String> roles,
            List<String> permissions,
            List<String> menuPermissions,
            StudentProfileView studentProfile) {
        this(user, emailVerified, roles, permissions, menuPermissions, studentProfile, List.of());
    }
}
