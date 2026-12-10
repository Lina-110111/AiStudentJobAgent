package com.campus.jobagent.modules.auth.dto;

public record ChangePasswordCommand(
        Long userId,
        String oldPassword,
        String newPassword,
        String clientIp,
        String userAgent
) {

    @Override
    public String toString() {
        return "ChangePasswordCommand[userId=" + userId
                + ", clientIp=" + clientIp
                + "]";
    }
}
