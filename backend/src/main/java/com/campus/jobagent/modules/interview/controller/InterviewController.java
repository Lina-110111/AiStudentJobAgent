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
 *
 * <p>两层权限控制：</p>
 * <ul>
 *   <li>@PreAuthorize 判断能否调用该接口（接口级授权）；</li>
 *   <li>Service 层的 requireSession 判断该场次是否属于当前学生（数据级授权）。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    /**
     * 创建面试训练：生成场次并按场景生成题目。
     *
     * @param request   场景类型、岗位（可选 jobId 或岗位名）、题目数量
     * @param principal 当前登录用户，由 JWT 过滤器写入，不能由前端传入
     * @return 新建场次信息，状态为 IN_PROGRESS
     */
    @PostMapping("/sessions")
    @PreAuthorize("hasAuthority('api.interview.create')")
    public Result<SessionView> create(@Valid @RequestBody CreateSessionRequest request,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("面试训练已创建", interviewService.createSession(request, principal));
    }

    /**
     * 历史训练分页查询，只返回当前学生自己的场次。
     *
     * @param query 页码、每页条数、状态与场景筛选
     * @return 分页结果，每条带平均总分
     */
    @GetMapping("/sessions/page")
    @PreAuthorize("hasAuthority('api.interview.page')")
    public Result<PageResult<SessionListItemView>> page(@ModelAttribute InterviewQuery query,
                                                        @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.pageSessions(query, principal));
    }

    /**
     * 查询单个训练场次详情。
     *
     * @param id 场次 ID；不属于本人时由 Service 抛出 403
     * @return 场次详情
     */
    @GetMapping("/sessions/{id}")
    @PreAuthorize("hasAuthority('api.interview.detail')")
    public Result<SessionView> detail(@PathVariable Long id,
                                      @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.getSession(id, principal));
    }

    /**
     * 查询场次的题目列表，按题号排序并合并本人已提交的答案。
     *
     * @param id 场次 ID
     * @return 题目列表，包含是否已作答及答案内容
     */
    @GetMapping("/sessions/{id}/questions")
    @PreAuthorize("hasAuthority('api.interview.questions')")
    public Result<List<QuestionView>> questions(@PathVariable Long id,
                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.listQuestions(id, principal));
    }

    /**
     * 提交或修改某道题的答案；修改答案会删除旧评分，之后可重新评分。
     *
     * @param id      场次 ID，已结束的场次不允许再作答
     * @param request 题目 ID 与答案内容
     * @return 保存后的答案
     */
    @PostMapping("/sessions/{id}/answers")
    @PreAuthorize("hasAuthority('api.interview.answer')")
    public Result<AnswerView> answer(@PathVariable Long id,
                                     @Valid @RequestBody SubmitAnswerRequest request,
                                     @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("回答已保存", interviewService.submitAnswer(id, request, principal));
    }

    /**
     * 对某条回答进行评分：优先大模型，失败自动降级为规则评分。
     *
     * @param id      场次 ID
     * @param request 回答 ID；已有评分时直接返回旧结果，保证幂等
     * @return 逻辑性、完整性、表达力与总分及改进建议
     */
    @PostMapping("/sessions/{id}/evaluate")
    @PreAuthorize("hasAuthority('api.interview.evaluate')")
    public Result<EvaluationView> evaluate(@PathVariable Long id,
                                           @Valid @RequestBody EvaluateRequest request,
                                           @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("评分完成", interviewService.evaluate(id, request, principal));
    }

    /**
     * 获取训练报告：逐题对齐题目、答案与评分，并计算四维平均分。
     *
     * @param id 场次 ID
     * @return 报告视图，含作答数、评分数、平均分和去重后的建议汇总
     */
    @GetMapping("/sessions/{id}/report")
    @PreAuthorize("hasAuthority('api.interview.report')")
    public Result<InterviewReportView> report(@PathVariable Long id,
                                              @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(interviewService.getReport(id, principal));
    }
}
