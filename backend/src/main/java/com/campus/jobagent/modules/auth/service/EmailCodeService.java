package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.vo.EmailCodeIssueResult;

public interface EmailCodeService {

    EmailCodeIssueResult issue(
            String email,
            Long userId,
            EmailCodePurpose purpose,
            String requesterIp);

    void verify(String email, EmailCodePurpose purpose, String code);
}
