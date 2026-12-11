package com.campus.jobagent.modules.policy.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.policy.dto.PolicySaveRequest;
import com.campus.jobagent.modules.policy.dto.PolicyStatusRequest;
import com.campus.jobagent.modules.policy.service.PolicyAdminService;
import com.campus.jobagent.modules.policy.vo.PolicyChunkRebuildView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/policies")
public class PolicyManagementController {

    private final PolicyAdminService policyAdminService;

    public PolicyManagementController(PolicyAdminService policyAdminService) {
        this.policyAdminService = policyAdminService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('api.policy.create')")
    public Result<PolicyDetailView> create(
            @Valid @RequestBody PolicySaveRequest request) {
        return Result.ok("政策创建成功", policyAdminService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('api.policy.update')")
    public Result<PolicyDetailView> update(
            @PathVariable Long id,
            @Valid @RequestBody PolicySaveRequest request) {
        return Result.ok("政策更新成功", policyAdminService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('api.policy.status')")
    public Result<PolicyChunkRebuildView> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody PolicyStatusRequest request) {
        return Result.ok("政策状态更新成功",
                policyAdminService.updateStatus(id, request.status()));
    }

    @PostMapping("/{id}/chunks/rebuild")
    @PreAuthorize("hasAuthority('api.policy.chunks.rebuild')")
    public Result<PolicyChunkRebuildView> rebuildChunks(@PathVariable Long id) {
        return Result.ok("知识片段重建完成", policyAdminService.rebuildChunks(id));
    }
}
