package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record RolePageQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size,

        @Size(max = 50, message = "角色关键词过长")
        String keyword,

        @Min(value = 0, message = "角色状态不正确")
        @Max(value = 1, message = "角色状态不正确")
        Integer status
) {
}
