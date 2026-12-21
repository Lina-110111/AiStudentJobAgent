/*
 * 【AI 面试训练模块】面试训练 REST 接口
 * 功能：提供 /api/v1/interviews 下创建训练、历史分页、详情、题目列表、提交答案、单题评分、报告查询 7 个接口。
 * 逻辑：每个接口用 api.interview.* 权限点控制；学生身份从 JwtPrincipal 取，Service 层再校验数据归属，保证只能看自己的训练。
 */
package com.campus.jobagent.modules.interview.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.interview.dto.CreateSessionRequest;
import com.campus.jobagent.modules.interview.dto.EvaluateRequest;
import com.campus.jobagent.modules.interview.dto.InterviewQuery;
import com.campus.jobagent.modules.interview.dto.SubmitAnswerRequest;
import com.campus.jobagent.modules.interview.service.InterviewService;
import com.campus.jobagent.modules.interview.vo.AnswerView;
import com.campus.jobagent.modules.interview.vo.EvaluationView;
import com.campus.jobagent.modules.interview.vo.InterviewReportView;
import com.campus.jobagent.modules.interview.vo.QuestionView;
import com.campus.jobagent.modules.interview.vo.SessionListItemView;
import com.campus.jobagent.modules.interview.vo.SessionView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 面试训练模块接口，统一前缀 /api/v1/interviews。
 */
@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping("/sessions")
    @PreAuthorize("hasAuthority('api.interview.create')")
    public Result<SessionView> create(@Valid @RequestBody CreateSessionRequest request,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("面试训练已创建", interviewService.createSession(request, principal));
    }

    @GetMapping("/sessions/page")
    @PreAuthorize("hasAuthority('api.interview.page')")
    public Result<PageResult<SessionListItemView>> page(@ModelAttribute InterviewQuery query,
                                                        @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.pageSessions(query, principal));
    }

    @GetMapping("/sessions/{id}")
    @PreAuthorize("hasAuthority('api.interview.detail')")
    public Result<SessionView> detail(@PathVariable Long id,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.getSession(id, principal));
    }

    @GetMapping("/sessions/{id}/questions")
    @PreAuthorize("hasAuthority('api.interview.questions')")
    public Result<List<QuestionView>> questions(@PathVariable Long id,
                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.listQuestions(id, principal));
    }

    @PostMapping("/sessions/{id}/answers")
    @PreAuthorize("hasAuthority('api.interview.answer')")
    public Result<AnswerView> answer(@PathVariable Long id,
                                     @Valid @RequestBody SubmitAnswerRequest request,
                                     @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("回答已保存", interviewService.submitAnswer(id, request, principal));
    }

    @PostMapping("/sessions/{id}/evaluate")
    @PreAuthorize("hasAuthority('api.interview.evaluate')")
    public Result<EvaluationView> evaluate(@PathVariable Long id,
                                           @Valid @RequestBody EvaluateRequest request,
                                           @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("评分完成", interviewService.evaluate(id, request, principal));
    }

    @GetMapping("/sessions/{id}/report")
    @PreAuthorize("hasAuthority('api.interview.report')")
    public Result<InterviewReportView> report(@PathVariable Long id,
                                              @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.getReport(id, principal));
    }
}
