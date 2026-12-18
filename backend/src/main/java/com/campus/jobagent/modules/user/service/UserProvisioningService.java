package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.dto.InvitationAcceptRequest;
import com.campus.jobagent.modules.user.dto.NonStudentUserRequest;
import com.campus.jobagent.modules.user.dto.UserDataScopeUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserRoleAssignRequest;
import com.campus.jobagent.modules.user.vo.AdminUserCreatedView;
import com.campus.jobagent.modules.user.vo.InvitationAcceptView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserInvitationView;
import com.campus.jobagent.modules.user.vo.UserScopeOptionsView;

public interface UserProvisioningService {

    AdminUserCreatedView createNonStudentUser(
            NonStudentUserRequest request,
            Long operatorUserId,
            String ipAddress,
            String userAgent);

    UserInvitationView inviteNonStudentUser(
            NonStudentUserRequest request,
            Long operatorUserId,
            String ipAddress,
            String userAgent);

    InvitationAcceptView acceptInvitation(
            InvitationAcceptRequest request,
            String ipAddress,
            String userAgent);

    UserDetailView assignRoles(
            Long operatorUserId,
            Long targetUserId,
            UserRoleAssignRequest request,
            String ipAddress,
            String userAgent);

    UserDetailView updateDataScope(
            Long operatorUserId,
            Long targetUserId,
            UserDataScopeUpdateRequest request,
            String ipAddress,
            String userAgent);

    UserScopeOptionsView scopeOptions();
}
