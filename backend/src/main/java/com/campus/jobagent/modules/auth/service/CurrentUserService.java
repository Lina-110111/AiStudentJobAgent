package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.CurrentUserView;

public interface CurrentUserService {

    CurrentUserView getCurrentUser(Long userId);
}
