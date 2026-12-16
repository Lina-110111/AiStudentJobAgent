package com.campus.jobagent.modules.job.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.job.dto.ApplicationQuery;
import com.campus.jobagent.modules.job.dto.ApplicationStatusRequest;
import com.campus.jobagent.modules.job.dto.JobApplyRequest;
import com.campus.jobagent.modules.job.dto.JobMatchRequest;
import com.campus.jobagent.modules.job.dto.JobPostRequest;
import com.campus.jobagent.modules.job.dto.JobQuery;
import com.campus.jobagent.modules.job.service.JobService;
import com.campus.jobagent.modules.job.vo.CompanyOption;
import com.campus.jobagent.modules.job.vo.JobApplicationView;
import com.campus.jobagent.modules.job.vo.JobMatchView;
import com.campus.jobagent.modules.job.vo.JobPostView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 岗位匹配与申请模块接口，统一前缀 /api/v1/jobs。
 */
@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.job.page')")
    public Result<PageResult<JobPostView>> pageJobs(@ModelAttribute JobQuery query,
                                                    @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(jobService.pageJobs(query, principal));
    }

    @GetMapping("/companies")
    @PreAuthorize("hasAuthority('api.job.companies')")
    public Result<List<CompanyOption>> listCompanies() {
        return Result.ok(jobService.listCompanies());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('api.job.create')")
    public Result<JobPostView> createJob(@Valid @RequestBody JobPostRequest request,
                                         @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("岗位发布成功", jobService.createJob(request, principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.job.detail')")
    public Result<JobPostView> getJob(@PathVariable Long id,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(jobService.getJob(id, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('api.job.update')")
    public Result<JobPostView> updateJob(@PathVariable Long id,
                                         @Valid @RequestBody JobPostRequest request,
                                         @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("岗位更新成功", jobService.updateJob(id, request, principal));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('api.job.delete')")
    public Result<Void> deleteJob(@PathVariable Long id,
                                  @AuthenticationPrincipal JwtPrincipal principal) {
        jobService.deleteJob(id, principal);
        return Result.ok("岗位已删除", null);
    }

    @PostMapping("/{id}/match")
    @PreAuthorize("hasAuthority('api.job.match')")
    public Result<JobMatchView> matchJob(@PathVariable Long id,
                                         @RequestBody(required = false) JobMatchRequest request,
                                         @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(jobService.matchJob(id, request, principal));
    }

    @PostMapping("/{id}/apply")
    @PreAuthorize("hasAuthority('api.job.apply')")
    public Result<JobApplicationView> applyJob(@PathVariable Long id,
                                               @RequestBody(required = false) JobApplyRequest request,
                                               @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("申请提交成功", jobService.applyJob(id, request, principal));
    }

    @GetMapping("/applications")
    @PreAuthorize("hasAuthority('api.job.application.page')")
    public Result<PageResult<JobApplicationView>> pageApplications(
            @ModelAttribute ApplicationQuery query,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(jobService.pageApplications(query, principal));
    }

    @PutMapping("/applications/{id}/status")
    @PreAuthorize("hasAuthority('api.job.application.status')")
    public Result<JobApplicationView> updateApplicationStatus(
            @PathVariable Long id,
            @Valid @RequestBody ApplicationStatusRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("申请状态更新成功", jobService.updateApplicationStatus(id, request, principal));
    }

    @PostMapping("/applications/{id}/withdraw")
    @PreAuthorize("hasAuthority('api.job.application.withdraw')")
    public Result<JobApplicationView> withdrawApplication(
            @PathVariable Long id,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("申请已撤回", jobService.withdrawApplication(id, principal));
    }
}
