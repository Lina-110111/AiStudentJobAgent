package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record RolePermissionUpdateRequest(
        @NotNull(message = "权限 ID 列表不能为空")
        List<Long> permissionIds
) {
}
