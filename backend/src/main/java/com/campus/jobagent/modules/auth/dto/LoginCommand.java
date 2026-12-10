package com.campus.jobagent.modules.auth.dto;

public record LoginCommand(
        String account,
        String password,
        String captchaChallengeId,
        String captchaAnswer,
        String clientIp,
        String userAgent
) {

    @Override
    public String toString() {
        return "LoginCommand[account=" + account
                + ", clientIp=" + clientIp
                + "]";
    }
}
