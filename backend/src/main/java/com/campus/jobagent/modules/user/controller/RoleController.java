package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.RolePageQuery;
import com.campus.jobagent.modules.user.service.RolePermissionReadService;
import com.campus.jobagent.modules.user.service.RoleQueryService;
import com.campus.jobagent.modules.user.vo.RoleDetailView;
import com.campus.jobagent.modules.user.vo.RoleListItemView;
import com.campus.jobagent.modules.user.vo.RolePermissionsView;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleQueryService roleQueryService;
    private final RolePermissionReadService rolePermissionReadService;

    public RoleController(
            RoleQueryService roleQueryService,
            RolePermissionReadService rolePermissionReadService) {
        this.roleQueryService = roleQueryService;
        this.rolePermissionReadService = rolePermissionReadService;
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
}
