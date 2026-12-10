package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UserPageQuery(
        @Min(value = 1, message = "page 不能小于 1")
        Integer page,

        @Min(value = 1, message = "size 不能小于 1")
        @Max(value = 200, message = "size 不能超过 200")
        Integer size,

        @Size(max = 50, message = "用户名搜索条件过长")
        String username,

        @Size(max = 50, message = "姓名搜索条件过长")
        String realName,

        @Size(max = 100, message = "邮箱搜索条件过长")
        String email,

        @Size(max = 20, message = "手机号搜索条件过长")
        String phone,

        @Size(max = 50, message = "角色编码过长")
        String roleCode,

        @Min(value = 0, message = "用户状态不正确")
        @Max(value = 1, message = "用户状态不正确")
        Integer status
) {
}
