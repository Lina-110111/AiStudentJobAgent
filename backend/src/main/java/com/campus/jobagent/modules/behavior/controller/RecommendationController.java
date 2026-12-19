package com.campus.jobagent.modules.behavior.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.behavior.service.RecommendationService;
import com.campus.jobagent.modules.behavior.vo.RecommendationResultView;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行为驱动的岗位推荐。用户身份只取自 JWT。
 */
@RestController
@RequestMapping("/api/v1/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('api.recommendation.list')")
    public Result<RecommendationResultView> recommendJobs(
            @RequestParam(value = "limit", defaultValue = "10") Integer limit,
            @AuthenticationPrincipal JwtPrincipal principal) {
        int safeLimit = limit == null ? 10 : limit;
        return Result.ok(recommendationService.recommendJobs(principal.userId(), safeLimit));
    }
}
