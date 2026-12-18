package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UserRoleAssignRequest(
        @NotEmpty(message = "至少分配一个角色")
        @Size(max = 4, message = "角色数量不能超过四个")
        List<@NotBlank(message = "角色编码不能为空") String> roleCodes
) {
}
