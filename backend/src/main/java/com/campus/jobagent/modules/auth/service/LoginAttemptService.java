package com.campus.jobagent.modules.auth.service;

public interface LoginAttemptService {

    void assertAllowed(String account, String clientIp);

    void recordFailure(String account, String clientIp);

    void resetAccount(String account);
}
