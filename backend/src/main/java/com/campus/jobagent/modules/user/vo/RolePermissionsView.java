package com.campus.jobagent.modules.user.vo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record RolePermissionsView(
        Long roleId,
        String roleCode,
        String roleName,
        List<RolePermissionItemView> permissions,
        Map<String, List<RolePermissionItemView>> permissionsByType
) {

    public RolePermissionsView {
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
        permissionsByType = permissionsByType == null
                ? Map.of()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<>(permissionsByType));
    }
}
