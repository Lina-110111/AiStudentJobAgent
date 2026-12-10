package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.user.dto.PermissionTreeQuery;
import com.campus.jobagent.modules.user.service.PermissionTreeService;
import com.campus.jobagent.modules.user.vo.PermissionTreeNodeView;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/permissions")
public class PermissionController {

    private final PermissionTreeService permissionTreeService;

    public PermissionController(PermissionTreeService permissionTreeService) {
        this.permissionTreeService = permissionTreeService;
    }

    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('api.permission.tree')")
    public Result<List<PermissionTreeNodeView>> tree(
            @ModelAttribute PermissionTreeQuery query) {
        return Result.ok(permissionTreeService.getTree(query.permissionType()));
    }
}
