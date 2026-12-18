package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.user.dto.NonStudentUserRequest;
import com.campus.jobagent.modules.user.dto.UserDataScopeUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserRoleAssignRequest;
import com.campus.jobagent.modules.user.service.UserProvisioningService;
import com.campus.jobagent.modules.user.vo.AdminUserCreatedView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserInvitationView;
import com.campus.jobagent.modules.user.vo.UserScopeOptionsView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserProvisioningController {

    private final UserProvisioningService provisioningService;

    public UserProvisioningController(UserProvisioningService provisioningService) {
        this.provisioningService = provisioningService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('api.user.create')")
    public Result<AdminUserCreatedView> create(
            @Valid @RequestBody NonStudentUserRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("用户创建成功，临时密码只显示一次", provisioningService.createNonStudentUser(
                request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PostMapping("/invitations")
    @PreAuthorize("hasAuthority('api.user.invite')")
    public Result<UserInvitationView> invite(
            @Valid @RequestBody NonStudentUserRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("邀请已创建，邀请令牌只显示一次", provisioningService.inviteNonStudentUser(
                request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('api.user.role.assign')")
    public Result<UserDetailView> assignRoles(
            @PathVariable Long id,
            @Valid @RequestBody UserRoleAssignRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("用户角色已更新", provisioningService.assignRoles(
                principal.userId(), id, request,
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PutMapping("/{id}/data-scope")
    @PreAuthorize("hasAuthority('api.user.data-scope.assign')")
    public Result<UserDetailView> updateDataScope(
            @PathVariable Long id,
            @Valid @RequestBody UserDataScopeUpdateRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("用户数据范围已更新", provisioningService.updateDataScope(
                principal.userId(), id, request,
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @GetMapping("/scope-options")
    @PreAuthorize("hasAuthority('api.user.data-scope.assign')")
    public Result<UserScopeOptionsView> scopeOptions() {
        return Result.ok(provisioningService.scopeOptions());
    }

    private JwtPrincipal requirePrincipal(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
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
