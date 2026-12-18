package com.campus.jobagent.modules.user.vo;

public record PermissionView(
        Long permissionId,
        String permissionCode,
        String permissionName,
        String permissionType,
        String resourcePath,
        Long parentId,
        Integer sortNo
) {
    public PermissionView(
            String permissionCode,
            String permissionName,
            String permissionType,
            String resourcePath,
            Long parentId,
            Integer sortNo) {
        this(null, permissionCode, permissionName, permissionType,
                resourcePath, parentId, sortNo);
    }
}
