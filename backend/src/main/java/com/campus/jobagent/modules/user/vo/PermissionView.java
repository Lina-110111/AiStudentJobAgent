package com.campus.jobagent.modules.user.vo;

public record PermissionView(
        String permissionCode,
        String permissionName,
        String permissionType,
        String resourcePath,
        Long parentId,
        Integer sortNo
) {
}
