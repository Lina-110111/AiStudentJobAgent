package com.campus.jobagent.modules.auth.dto;

public record RegisterCommand(
        String username,
        String password,
        String realName,
        String email,
        String emailCode,
        String captchaChallengeId,
        String captchaAnswer,
        String phone,
        String studentNo,
        Long classId,
        String education,
        Integer graduationYear,
        String skills,
        String jobIntention,
        String clientIp,
        String userAgent
) {

    @Override
    public String toString() {
        return "RegisterCommand[username=" + username
                + ", email=" + email
                + ", studentNo=" + studentNo
                + ", classId=" + classId
                + ", clientIp=" + clientIp
                + "]";
    }
}
