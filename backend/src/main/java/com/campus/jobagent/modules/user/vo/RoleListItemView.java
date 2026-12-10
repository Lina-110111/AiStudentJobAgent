package com.campus.jobagent.modules.user.vo;

public record RoleListItemView(
        Long roleId,
        String roleCode,
        String roleName,
        String description,
        Integer status,
        long permissionCount,
        long userCount
) {
}
