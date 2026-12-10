package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.AdminUserUpdateRequest;
import com.campus.jobagent.modules.user.dto.SelfProfileUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserLogPageQuery;
import com.campus.jobagent.modules.user.dto.UserPageQuery;
import com.campus.jobagent.modules.user.dto.UserStatusUpdateRequest;
import com.campus.jobagent.modules.user.service.PersonalProfileService;
import com.campus.jobagent.modules.user.service.UserAdminService;
import com.campus.jobagent.modules.user.vo.LoginLogView;
import com.campus.jobagent.modules.user.vo.OperationLogView;
import com.campus.jobagent.modules.user.vo.PasswordResetResultView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserListItemView;
import com.campus.jobagent.modules.user.vo.UserProfileView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserManagementController {

    private final UserAdminService userAdminService;
    private final PersonalProfileService personalProfileService;

    public UserManagementController(
            UserAdminService userAdminService,
            PersonalProfileService personalProfileService) {
        this.userAdminService = userAdminService;
        this.personalProfileService = personalProfileService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.user.page')")
    public Result<PageResult<UserListItemView>> page(
            @Valid @ModelAttribute UserPageQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.page(principal.userId(), query));
    }

    @GetMapping("/profile")
    @PreAuthorize("hasAuthority('api.user.profile.get')")
    public Result<UserProfileView> profile(Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(personalProfileService.getProfile(principal.userId()));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasAuthority('api.user.profile.update')")
    public Result<UserProfileView> updateProfile(
            @Valid @RequestBody SelfProfileUpdateRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(personalProfileService.updateProfile(
                principal.userId(),
                request,
                clientIp(servletRequest),
                userAgent(servletRequest)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.user.detail')")
    public Result<UserDetailView> detail(
            @PathVariable Long id,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.detail(principal.userId(), id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('api.user.update')")
    public Result<UserDetailView> update(
            @PathVariable Long id,
            @Valid @RequestBody AdminUserUpdateRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.update(
                principal.userId(),
                id,
                request,
                clientIp(servletRequest),
                userAgent(servletRequest)));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('api.user.status.update')")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UserStatusUpdateRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        userAdminService.updateStatus(
                principal.userId(),
                id,
                request.status(),
                clientIp(servletRequest),
                userAgent(servletRequest));
        return Result.ok("用户状态更新成功", null);
    }

    @PostMapping("/{id}/password-reset")
    @PreAuthorize("hasAuthority('api.user.password-reset')")
    public Result<PasswordResetResultView> resetPassword(
            @PathVariable Long id,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.resetPassword(
                principal.userId(),
                id,
                clientIp(servletRequest),
                userAgent(servletRequest)));
    }

    @GetMapping("/{id}/login-logs")
    @PreAuthorize("hasAuthority('api.user.login-log.page')")
    public Result<PageResult<LoginLogView>> loginLogs(
            @PathVariable Long id,
            @Valid @ModelAttribute UserLogPageQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.loginLogs(
                principal.userId(), id, query));
    }

    @GetMapping("/{id}/operation-logs")
    @PreAuthorize("hasAuthority('api.user.operation-log.page')")
    public Result<PageResult<OperationLogView>> operationLogs(
            @PathVariable Long id,
            @Valid @ModelAttribute UserLogPageQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(userAdminService.operationLogs(
                principal.userId(), id, query));
    }

    private JwtPrincipal requirePrincipal(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof JwtPrincipal principal
                && principal.userId() != null) {
            return principal;
        }
        throw new BizException(ResultCode.UNAUTHORIZED);
    }

    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        String value = request.getHeader(HttpHeaders.USER_AGENT);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
    }
}
