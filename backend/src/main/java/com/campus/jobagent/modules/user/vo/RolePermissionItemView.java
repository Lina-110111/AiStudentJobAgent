package com.campus.jobagent.modules.user.vo;

public record RolePermissionItemView(
        Long permissionId,
        String permissionCode,
        String permissionName,
        String permissionType,
        Long parentId,
        String resourcePath,
        String httpMethod,
        Integer sortNo,
        Integer status
) {
}
