package com.campus.jobagent.modules.auth.dto;

import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmailCodeRequest(
        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱不能超过 100 个字符")
        String email,

        @NotNull(message = "邮箱验证码用途不能为空")
        EmailCodePurpose purpose,

        @NotBlank(message = "验证码挑战 ID 不能为空")
        @Size(max = 36, message = "验证码挑战 ID 长度不正确")
        String captchaChallengeId,

        @NotBlank(message = "验证码答案不能为空")
        @Size(max = 128, message = "验证码答案长度不正确")
        String captchaAnswer
) {
}
