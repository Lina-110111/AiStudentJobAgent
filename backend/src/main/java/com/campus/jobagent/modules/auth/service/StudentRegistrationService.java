package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.dto.RegisterCommand;
import com.campus.jobagent.modules.auth.vo.RegisterResultView;

public interface StudentRegistrationService {

    RegisterResultView register(RegisterCommand command);
}
