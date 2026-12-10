package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.dto.SelfProfileUpdateRequest;
import com.campus.jobagent.modules.user.vo.UserProfileView;

public interface PersonalProfileService {

    UserProfileView getProfile(Long userId);

    UserProfileView updateProfile(
            Long userId,
            SelfProfileUpdateRequest request,
            String ipAddress,
            String userAgent);
}
