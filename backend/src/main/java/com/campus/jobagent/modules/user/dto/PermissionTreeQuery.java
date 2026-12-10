package com.campus.jobagent.modules.user.dto;

import com.campus.jobagent.modules.user.enums.PermissionType;

public record PermissionTreeQuery(
        PermissionType permissionType
) {
}
