package com.campus.jobagent.modules.user.vo;

public record RoleDetailView(
        Long roleId,
        String roleCode,
        String roleName,
        String description,
        Integer status,
        long permissionCount,
        long userCount
) {
}
