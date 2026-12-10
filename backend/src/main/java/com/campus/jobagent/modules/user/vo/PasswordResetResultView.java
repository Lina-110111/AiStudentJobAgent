package com.campus.jobagent.modules.user.vo;

public record PasswordResetResultView(
        Long userId,
        String temporaryPassword,
        boolean mustChangePassword,
        int revokedSessionCount
) {

    @Override
    public String toString() {
        return "PasswordResetResultView[userId=" + userId
                + ", mustChangePassword=" + mustChangePassword
                + ", revokedSessionCount=" + revokedSessionCount
                + "]";
    }
}
