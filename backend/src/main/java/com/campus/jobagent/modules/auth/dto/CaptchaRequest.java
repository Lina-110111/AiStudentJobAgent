package com.campus.jobagent.modules.auth.dto;

import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.CaptchaType;
import jakarta.validation.constraints.NotNull;

public record CaptchaRequest(
        @NotNull(message = "验证码类型不能为空")
        CaptchaType type,

        @NotNull(message = "验证码场景不能为空")
        CaptchaScene scene
) {
}
