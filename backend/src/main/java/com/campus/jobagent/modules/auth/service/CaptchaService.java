package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.CaptchaType;
import com.campus.jobagent.modules.auth.vo.CaptchaChallengeView;

public interface CaptchaService {

    CaptchaChallengeView createChallenge(
            CaptchaScene scene,
            CaptchaType type,
            String requesterIp);

    void verify(String challengeId, CaptchaScene scene, String answer);
}
