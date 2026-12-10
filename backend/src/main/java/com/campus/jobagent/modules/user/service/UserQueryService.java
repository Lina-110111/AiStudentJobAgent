package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.vo.UserAccountView;

import java.util.Optional;

public interface UserQueryService {

    Optional<UserAccountView> findByLoginAccount(String account);

    Optional<UserAccountView> findByEmail(String email);

    Optional<UserAccountView> findById(Long userId);
}
