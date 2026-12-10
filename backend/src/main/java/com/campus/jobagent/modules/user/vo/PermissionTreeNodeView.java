package com.campus.jobagent.modules.user.vo;

import java.util.List;

public record PermissionTreeNodeView(
        Long id,
        String label,
        String permissionCode,
        String permissionName,
        String permissionType,
        Long parentId,
        String resourcePath,
        String httpMethod,
        Integer sortNo,
        Integer status,
        boolean parentMissing,
        boolean cycleDetected,
        List<PermissionTreeNodeView> children
) {

    public PermissionTreeNodeView {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
