package com.campus.jobagent.modules.internship.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.internship.dto.ApprovalRequest;
import com.campus.jobagent.modules.internship.dto.EvaluationRequest;
import com.campus.jobagent.modules.internship.dto.InternshipApplyRequest;
import com.campus.jobagent.modules.internship.dto.InternshipLogRequest;
import com.campus.jobagent.modules.internship.dto.InternshipQuery;
import com.campus.jobagent.modules.internship.service.InternshipService;
import com.campus.jobagent.modules.internship.vo.EvaluationSummaryView;
import com.campus.jobagent.modules.internship.vo.InternshipActionResultView;
import com.campus.jobagent.modules.internship.vo.InternshipCompanyView;
import com.campus.jobagent.modules.internship.vo.InternshipDetailView;
import com.campus.jobagent.modules.internship.vo.InternshipListItemView;
import com.campus.jobagent.modules.internship.vo.InternshipLogView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 实习管理模块接口，统一前缀 /api/v1/internships。
 */
@RestController
@RequestMapping("/api/v1/internships")
public class InternshipController {

    private final InternshipService internshipService;

    public InternshipController(InternshipService internshipService) {
        this.internshipService = internshipService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('api.internship.create')")
    public Result<InternshipActionResultView> create(
            @Valid @RequestBody InternshipApplyRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("实习申请已提交", internshipService.createApplication(request, principal));
    }

    @GetMapping("/companies")
    @PreAuthorize("hasAuthority('api.internship.create')")
    public Result<List<InternshipCompanyView>> companies() {
        return Result.ok(internshipService.listCompanies());
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.internship.page')")
    public Result<PageResult<InternshipListItemView>> page(
            @ModelAttribute InternshipQuery query,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(internshipService.pageApplications(query, principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.internship.detail')")
    public Result<InternshipDetailView> detail(@PathVariable Long id,
                                               @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(internshipService.getDetail(id, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('api.internship.update')")
    public Result<InternshipActionResultView> update(
            @PathVariable Long id,
            @Valid @RequestBody InternshipApplyRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("实习申请已更新", internshipService.updateApplication(id, request, principal));
    }

    @PostMapping("/{id}/resubmit")
    @PreAuthorize("hasAuthority('api.internship.resubmit')")
    public Result<InternshipActionResultView> resubmit(@PathVariable Long id,
                                                       @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("已重新提交", internshipService.resubmit(id, principal));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('api.internship.approve')")
    public Result<InternshipActionResultView> approve(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("审批已通过", internshipService.approve(id, request, principal));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAuthority('api.internship.return')")
    public Result<InternshipActionResultView> returnBack(
            @PathVariable Long id,
            @Valid @RequestBody ApprovalRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("已退回学生修改", internshipService.returnBack(id, request, principal));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('api.internship.reject')")
    public Result<InternshipActionResultView> reject(
            @PathVariable Long id,
            @Valid @RequestBody ApprovalRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("申请已驳回", internshipService.reject(id, request, principal));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('api.internship.complete')")
    public Result<InternshipActionResultView> complete(@PathVariable Long id,
                                                       @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("实习已结束", internshipService.complete(id, principal));
    }

    @PostMapping("/{id}/logs")
    @PreAuthorize("hasAuthority('api.internship.log.create')")
    public Result<InternshipLogView> addLog(
            @PathVariable Long id,
            @Valid @RequestBody InternshipLogRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("实习日志已提交", internshipService.addLog(id, request, principal));
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("hasAuthority('api.internship.log.page')")
    public Result<PageResult<InternshipLogView>> pageLogs(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(internshipService.pageLogs(id, page, size, principal));
    }

    @PostMapping("/{id}/evaluations")
    @PreAuthorize("hasAuthority('api.internship.evaluation.create')")
    public Result<EvaluationSummaryView> submitEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody EvaluationRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("评价已提交", internshipService.submitEvaluation(id, request, principal));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasAuthority('api.internship.evaluation.summary')")
    public Result<EvaluationSummaryView> summary(@PathVariable Long id,
                                                 @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(internshipService.getSummary(id, principal));
    }
}
