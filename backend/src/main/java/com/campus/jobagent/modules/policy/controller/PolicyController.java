package com.campus.jobagent.modules.policy.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.policy.dto.PolicyPageQuery;
import com.campus.jobagent.modules.policy.dto.PolicyQaHistoryQuery;
import com.campus.jobagent.modules.policy.dto.PolicyQaRequest;
import com.campus.jobagent.modules.policy.service.PolicyQaService;
import com.campus.jobagent.modules.policy.service.PolicyQueryService;
import com.campus.jobagent.modules.policy.vo.PolicyCategoryView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;
import com.campus.jobagent.modules.policy.vo.PolicyListItemView;
import com.campus.jobagent.modules.policy.vo.PolicyQaAnswerView;
import com.campus.jobagent.modules.policy.vo.PolicyQaRecordView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final PolicyQueryService policyQueryService;

    private final PolicyQaService policyQaService;

    public PolicyController(
            PolicyQueryService policyQueryService,
            PolicyQaService policyQaService) {
        this.policyQueryService = policyQueryService;
        this.policyQaService = policyQaService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.policy.page')")
    public Result<PageResult<PolicyListItemView>> page(
            @Valid @ModelAttribute PolicyPageQuery query,
            Authentication authentication) {
        requirePrincipal(authentication);
        boolean canManage = authentication.getAuthorities().stream()
                .anyMatch(authority -> "api.policy.update".equals(authority.getAuthority()));
        return Result.ok(policyQueryService.page(query, canManage));
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('api.policy.categories')")
    public Result<List<PolicyCategoryView>> categories() {
        return Result.ok(policyQueryService.listCategories());
    }

    @GetMapping("/search")
    @PreAuthorize("hasAuthority('api.policy.search')")
    public Result<List<PolicyListItemView>> search(
            @RequestParam("keyword") String keyword,
            @RequestParam(value = "limit", required = false) Integer limit) {
        if (!StringUtils.hasText(keyword)) {
            throw new BizException(ResultCode.PARAM_INVALID, "搜索关键词不能为空");
        }
        return Result.ok(policyQueryService.search(keyword, limit));
    }

    @GetMapping("/qa/history")
    @PreAuthorize("hasAuthority('api.policy.qa.history')")
    public Result<PageResult<PolicyQaRecordView>> history(
            @Valid @ModelAttribute PolicyQaHistoryQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(policyQaService.history(principal.userId(), query));
    }

    @PostMapping("/qa")
    @PreAuthorize("hasAuthority('api.policy.qa')")
    public Result<PolicyQaAnswerView> ask(
            @Valid @RequestBody PolicyQaRequest request,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(policyQaService.ask(principal.userId(), request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.policy.detail')")
    public Result<PolicyDetailView> detail(@PathVariable Long id) {
        return Result.ok(policyQueryService.detail(id));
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
}
