package com.campus.jobagent.modules.internship.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.internship.dto.LogReviewRequest;
import com.campus.jobagent.modules.internship.service.InternshipService;
import com.campus.jobagent.modules.internship.vo.InternshipLogView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 实习日志批阅接口，路径为 /api/v1/internships/logs/{logId}/review。
 */
@RestController
@RequestMapping("/api/v1/internships")
public class InternshipLogController {

    private final InternshipService internshipService;

    public InternshipLogController(InternshipService internshipService) {
        this.internshipService = internshipService;
    }

    @PostMapping("/logs/{logId}/review")
    @PreAuthorize("hasAuthority('api.internship.log.review')")
    public Result<InternshipLogView> review(
            @PathVariable Long logId,
            @Valid @RequestBody LogReviewRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("批阅已保存", internshipService.reviewLog(logId, request, principal));
    }
}
