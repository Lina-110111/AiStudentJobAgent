package com.campus.jobagent.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "旧密码不能为空")
        @Size(max = 100, message = "旧密码长度不正确")
        String oldPassword,

        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 72, message = "新密码长度需为 8-72 个字符")
        String newPassword
) {
}
