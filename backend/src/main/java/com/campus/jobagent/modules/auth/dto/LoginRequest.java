package com.campus.jobagent.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "账号不能为空")
        @Size(max = 100, message = "账号不能超过 100 个字符")
        String account,

        @NotBlank(message = "密码不能为空")
        @Size(max = 100, message = "密码长度不正确")
        String password,

        @NotBlank(message = "验证码挑战 ID 不能为空")
        @Size(max = 36, message = "验证码挑战 ID 长度不正确")
        String captchaChallengeId,

        @NotBlank(message = "验证码答案不能为空")
        @Size(max = 128, message = "验证码答案长度不正确")
        String captchaAnswer
) {
}
