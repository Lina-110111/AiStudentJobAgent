package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.RolePermissionUpdateRequest;
import com.campus.jobagent.modules.user.dto.RolePageQuery;
import com.campus.jobagent.modules.user.service.RolePermissionAdminService;
import com.campus.jobagent.modules.user.service.RolePermissionReadService;
import com.campus.jobagent.modules.user.service.RoleQueryService;
import com.campus.jobagent.modules.user.vo.RoleDetailView;
import com.campus.jobagent.modules.user.vo.RoleListItemView;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleQueryService roleQueryService;
    private final RolePermissionReadService rolePermissionReadService;
    private final RolePermissionAdminService rolePermissionAdminService;

    public RoleController(
            RoleQueryService roleQueryService,
            RolePermissionReadService rolePermissionReadService,
            RolePermissionAdminService rolePermissionAdminService) {
        this.roleQueryService = roleQueryService;
        this.rolePermissionReadService = rolePermissionReadService;
        this.rolePermissionAdminService = rolePermissionAdminService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.role.list')")
    public Result<PageResult<RoleListItemView>> page(
            @Valid @ModelAttribute RolePageQuery query) {
        return Result.ok(roleQueryService.page(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.role.list')")
    public Result<RoleDetailView> detail(@PathVariable Long id) {
        return Result.ok(roleQueryService.detail(id));
    }

    @GetMapping("/{roleCode}/permissions")
    @PreAuthorize("hasAuthority('api.role.permission.get')")
    public Result<RolePermissionsView> permissions(
            @PathVariable String roleCode) {
        return Result.ok(rolePermissionReadService.findByRoleCode(roleCode));
    }

    @PutMapping("/{roleCode}/permissions")
    @PreAuthorize("hasAuthority('api.role.permission.update')")
    public Result<RolePermissionsView> replacePermissions(
            @PathVariable String roleCode,
            @Valid @RequestBody RolePermissionUpdateRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("角色权限已保存", rolePermissionAdminService.replacePermissions(
                roleCode, request, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @PostMapping("/{roleCode}/permissions/{permissionCode}")
    @PreAuthorize("hasAuthority('api.role.permission.update')")
    public Result<RolePermissionsView> addPermission(
            @PathVariable String roleCode,
            @PathVariable String permissionCode,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("角色权限已新增", rolePermissionAdminService.addPermission(
                roleCode, permissionCode, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
    }

    @DeleteMapping("/{roleCode}/permissions/{permissionCode}")
    @PreAuthorize("hasAuthority('api.role.permission.update')")
    public Result<RolePermissionsView> removePermission(
            @PathVariable String roleCode,
            @PathVariable String permissionCode,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok("角色权限已移除", rolePermissionAdminService.removePermission(
                roleCode, permissionCode, principal.userId(),
                clientIp(servletRequest), userAgent(servletRequest)));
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
