package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.LoginCommand;
import com.campus.jobagent.modules.auth.vo.LoginResultView;

public interface AuthService {

    LoginResultView login(LoginCommand command);

    void logout(String jti, Long userId, String clientIp, String userAgent);

    void changePassword(ChangePasswordCommand command);
}
