package com.campus.jobagent.modules.auth.vo;

import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.CaptchaType;

import java.time.LocalDateTime;
import java.util.List;

public record CaptchaChallengeView(
        String challengeId,
        CaptchaType challengeType,
        CaptchaScene scene,
        LocalDateTime expiresAt,
        String prompt,
        String imageSvg,
        List<CaptchaSequenceOption> options
) {
}
