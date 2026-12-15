package com.campus.jobagent.modules.dashboard.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.dashboard.dto.DashboardQuery;
import com.campus.jobagent.modules.dashboard.service.DashboardService;
import com.campus.jobagent.modules.dashboard.vo.ApplicationTrendView;
import com.campus.jobagent.modules.dashboard.vo.DashboardOverviewView;
import com.campus.jobagent.modules.dashboard.vo.EmploymentRateView;
import com.campus.jobagent.modules.dashboard.vo.IndustryDistributionView;
import com.campus.jobagent.modules.dashboard.vo.PersonalDashboardView;
import com.campus.jobagent.modules.dashboard.vo.SalaryAnalysisView;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('api.dashboard.overview')")
    public Result<DashboardOverviewView> overview(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.overview(principal.userId(), query));
    }

    @GetMapping("/personal")
    @PreAuthorize("hasAuthority('api.dashboard.personal')")
    public Result<PersonalDashboardView> personal(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.personal(principal.userId(), query));
    }

    @GetMapping("/employment-rate")
    @PreAuthorize("hasAuthority('api.dashboard.employment-rate')")
    public Result<EmploymentRateView> employmentRate(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.employmentRate(principal.userId(), query));
    }

    @GetMapping("/industry-distribution")
    @PreAuthorize("hasAuthority('api.dashboard.industry-distribution')")
    public Result<IndustryDistributionView> industryDistribution(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.industryDistribution(principal.userId(), query));
    }

    @GetMapping("/salary-analysis")
    @PreAuthorize("hasAuthority('api.dashboard.salary-analysis')")
    public Result<SalaryAnalysisView> salaryAnalysis(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.salaryAnalysis(principal.userId(), query));
    }

    @GetMapping("/application-trend")
    @PreAuthorize("hasAuthority('api.dashboard.application-trend')")
    public Result<ApplicationTrendView> applicationTrend(
            @ModelAttribute DashboardQuery query,
            Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(dashboardService.applicationTrend(principal.userId(), query));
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
