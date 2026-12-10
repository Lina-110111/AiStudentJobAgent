package com.campus.jobagent.modules.auth.mail;

import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;

import java.time.LocalDateTime;

public record EmailCodeMessage(
        String email,
        EmailCodePurpose purpose,
        String code,
        LocalDateTime expiresAt
) {

    @Override
    public String toString() {
        return "EmailCodeMessage[email=" + email
                + ", purpose=" + purpose
                + ", expiresAt=" + expiresAt
                + "]";
    }
}
