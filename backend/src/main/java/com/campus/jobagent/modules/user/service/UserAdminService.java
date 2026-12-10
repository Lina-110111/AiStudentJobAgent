package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.AdminUserUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserLogPageQuery;
import com.campus.jobagent.modules.user.dto.UserPageQuery;
import com.campus.jobagent.modules.user.vo.LoginLogView;
import com.campus.jobagent.modules.user.vo.OperationLogView;
import com.campus.jobagent.modules.user.vo.PasswordResetResultView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserListItemView;

public interface UserAdminService {

    PageResult<UserListItemView> page(
            Long operatorUserId,
            UserPageQuery query);

    UserDetailView detail(Long operatorUserId, Long targetUserId);

    UserDetailView update(
            Long operatorUserId,
            Long targetUserId,
            AdminUserUpdateRequest request,
            String ipAddress,
            String userAgent);

    void updateStatus(
            Long operatorUserId,
            Long targetUserId,
            Integer status,
            String ipAddress,
            String userAgent);

    PasswordResetResultView resetPassword(
            Long operatorUserId,
            Long targetUserId,
            String ipAddress,
            String userAgent);

    PageResult<LoginLogView> loginLogs(
            Long operatorUserId,
            Long targetUserId,
            UserLogPageQuery query);

    PageResult<OperationLogView> operationLogs(
            Long operatorUserId,
            Long targetUserId,
            UserLogPageQuery query);
}
