package com.campus.jobagent.modules.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InvitationAcceptRequest(
        @NotBlank(message = "邀请令牌不能为空")
        @Size(max = 256, message = "邀请令牌格式不正确")
        String token,

        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需为 8-72 个字符")
        String newPassword
) {
}
