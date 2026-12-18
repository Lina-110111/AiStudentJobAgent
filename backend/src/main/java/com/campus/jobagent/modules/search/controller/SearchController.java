package com.campus.jobagent.modules.search.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.search.dto.JobSearchQuery;
import com.campus.jobagent.modules.search.dto.PolicySearchQuery;
import com.campus.jobagent.modules.search.service.IndexAdminService;
import com.campus.jobagent.modules.search.service.JobSearchService;
import com.campus.jobagent.modules.search.service.PolicySearchService;
import com.campus.jobagent.modules.search.vo.IndexStatusView;
import com.campus.jobagent.modules.search.vo.JobSearchHitView;
import com.campus.jobagent.modules.search.vo.PolicySearchHitView;
import com.campus.jobagent.modules.search.vo.SearchPageResult;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 全文检索接口（成员3）。
 * GET  /api/v1/search/jobs     岗位中文全文检索
 * GET  /api/v1/search/policies 政策中文全文检索
 * GET  /api/v1/search/index/status      索引状态
 * POST /api/v1/search/index/jobs/rebuild     重建岗位索引
 * POST /api/v1/search/index/policies/rebuild 重建政策索引
 */
@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final JobSearchService jobSearchService;
    private final PolicySearchService policySearchService;
    private final IndexAdminService indexAdminService;

    public SearchController(JobSearchService jobSearchService,
                            PolicySearchService policySearchService,
                            IndexAdminService indexAdminService) {
        this.jobSearchService = jobSearchService;
        this.policySearchService = policySearchService;
        this.indexAdminService = indexAdminService;
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('api.search.jobs')")
    public Result<SearchPageResult<JobSearchHitView>> searchJobs(@ModelAttribute JobSearchQuery query) {
        return Result.ok(jobSearchService.search(query));
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAuthority('api.search.policies')")
    public Result<SearchPageResult<PolicySearchHitView>> searchPolicies(@ModelAttribute PolicySearchQuery query) {
        return Result.ok(policySearchService.search(query));
    }

    @GetMapping("/index/status")
    @PreAuthorize("hasAuthority('api.search.index.status')")
    public Result<List<IndexStatusView>> indexStatus() {
        return Result.ok(indexAdminService.status());
    }

    @PostMapping("/index/jobs/rebuild")
    @PreAuthorize("hasAuthority('api.search.index.rebuild')")
    public Result<IndexStatusView> rebuildJobs() {
        return Result.ok("岗位索引重建完成", indexAdminService.rebuildJobs());
    }

    @PostMapping("/index/policies/rebuild")
    @PreAuthorize("hasAuthority('api.search.index.rebuild')")
    public Result<IndexStatusView> rebuildPolicies() {
        return Result.ok("政策索引重建完成", indexAdminService.rebuildPolicies());
    }
}
