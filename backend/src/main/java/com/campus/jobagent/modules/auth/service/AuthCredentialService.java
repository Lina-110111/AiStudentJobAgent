package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.AuthCredentials;

import java.util.Optional;

public interface AuthCredentialService {

    Optional<AuthCredentials> findByLoginAccount(String account);

    Optional<AuthCredentials> findById(Long userId);
}
