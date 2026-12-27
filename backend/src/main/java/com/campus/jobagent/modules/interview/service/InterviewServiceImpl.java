/*
 * 【AI 面试训练模块】面试训练业务实现
 * 功能：实现创建训练并落题、题目与作答查询、答题写入、单题评分、报告聚合、历史分页和完成状态刷新。
 * 逻辑：关键逻辑：所有查询限定当前学生；答题按 (question_id, user_id) 幂等更新并清理旧评分；评分先查已有结果、再捕获唯一键冲突返回已有评分；全部题目答完且评分后刷新为 FINISHED 并发送完成通知。
 */
package com.campus.jobagent.modules.interview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.interview.dto.CreateSessionRequest;
import com.campus.jobagent.modules.interview.dto.EvaluateRequest;
import com.campus.jobagent.modules.interview.dto.InterviewQuery;
import com.campus.jobagent.modules.interview.dto.SubmitAnswerRequest;
import com.campus.jobagent.modules.interview.entity.InterviewAnswer;
import com.campus.jobagent.modules.interview.entity.InterviewEvaluation;
import com.campus.jobagent.modules.interview.entity.InterviewQuestion;
import com.campus.jobagent.modules.interview.entity.InterviewSession;
import com.campus.jobagent.modules.interview.enums.InterviewSceneType;
import com.campus.jobagent.modules.interview.enums.InterviewStatus;
import com.campus.jobagent.modules.interview.mapper.InterviewAnswerMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewEvaluationMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewQuestionMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewSessionMapper;
import com.campus.jobagent.modules.interview.vo.AnswerView;
import com.campus.jobagent.modules.interview.vo.EvaluationView;
import com.campus.jobagent.modules.interview.vo.InterviewReportView;
import com.campus.jobagent.modules.interview.vo.QuestionReportView;
import com.campus.jobagent.modules.interview.vo.QuestionView;
import com.campus.jobagent.modules.interview.vo.SessionListItemView;
import com.campus.jobagent.modules.interview.vo.SessionView;
import com.campus.jobagent.modules.job.service.JobReferenceQueryService;
import com.campus.jobagent.modules.job.vo.JobReferenceView;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 面试训练业务实现。所有查询都限定为当前登录学生本人数据。
 *
 * <p>核心流程：创建场次并生成题目 → 学生逐题作答 → 单题评分（AI 优先、规则兜底）→
 * 全部作答且全部评分后自动置为 FINISHED 并发送通知。</p>
 */
@Service
public class InterviewServiceImpl implements InterviewService {

    /** 前端未指定题目数量时的默认题数 */
    private static final int DEFAULT_QUESTION_COUNT = 5;

    private final InterviewSessionMapper sessionMapper;

    private final InterviewQuestionMapper questionMapper;

    private final InterviewAnswerMapper answerMapper;

    private final InterviewEvaluationMapper evaluationMapper;

    private final InterviewQuestionGenerator questionGenerator;

    private final InterviewEvaluator evaluator;

    private final JobReferenceQueryService jobReferenceQueryService;

    private final NotificationService notificationService;

    public InterviewServiceImpl(InterviewSessionMapper sessionMapper,
                                InterviewQuestionMapper questionMapper,
                                InterviewAnswerMapper answerMapper,
                                InterviewEvaluationMapper evaluationMapper,
                                InterviewQuestionGenerator questionGenerator,
                                InterviewEvaluator evaluator,
                                JobReferenceQueryService jobReferenceQueryService,
                                NotificationService notificationService) {
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.evaluationMapper = evaluationMapper;
        this.questionGenerator = questionGenerator;
        this.evaluator = evaluator;
        this.jobReferenceQueryService = jobReferenceQueryService;
        this.notificationService = notificationService;
    }

    /** 创建训练：确定场景与岗位（有 jobId 时用岗位名）→ 生成题目 → 落场次与题目，题号从 1 递增。 */
    @Override
    @Transactional
    public SessionView createSession(CreateSessionRequest request, JwtPrincipal principal) {
        InterviewSceneType sceneType = parseSceneType(request.sceneType());
        int expected = request.questionCount() == null ? DEFAULT_QUESTION_COUNT : request.questionCount();
        // 传了 jobId 就校验岗位可见性并取岗位名，保证训练与真实岗位关联
        JobReferenceView job = request.jobId() == null
                ? null
                : jobReferenceQueryService.requireVisibleJob(request.jobId(), principal);
        String position = job != null
                ? job.jobName()
                : StringUtils.hasText(request.position()) ? request.position().trim() : null;
        List<String> contents = questionGenerator.generate(sceneType, position, expected);
        if (contents.isEmpty()) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "面试题目生成失败，请稍后重试");
        }

        InterviewSession session = new InterviewSession();
        session.setUserId(principal.userId());
        session.setJobId(job == null ? null : job.jobId());
        session.setSceneType(sceneType);
        session.setPosition(position);
        session.setStatus(InterviewStatus.IN_PROGRESS);
        session.setQuestionCount(contents.size());
        session.setStartedAt(LocalDateTime.now());
        sessionMapper.insert(session);

        int order = 1;
        for (String content : contents) {
            InterviewQuestion question = new InterviewQuestion();
            question.setSessionId(session.getId());
            question.setQuestionContent(content);
            question.setQuestionOrder(order++);
            questionMapper.insert(question);
        }
        return toView(session);
    }

    /**
     * 查询单个场次详情。
     *
     * @param sessionId 场次 ID
     * @param principal 当前登录用户
     * @return 场次视图；不存在返回 404，非本人返回 403
     */
    @Override
    public SessionView getSession(Long sessionId, JwtPrincipal principal) {
        return toView(requireSession(sessionId, principal));
    }

    /** 题目列表：按题号排序，并把当前学生已提交的答案合并进去，前端据此定位第一道未答题。 */
    @Override
    public List<QuestionView> listQuestions(Long sessionId, JwtPrincipal principal) {
        requireSession(sessionId, principal);
        List<InterviewQuestion> questions = questionMapper.selectList(
                Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, sessionId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));
        Map<Long, String> answerMap = answerMapper.selectList(
                        Wrappers.<InterviewAnswer>lambdaQuery()
                                .eq(InterviewAnswer::getSessionId, sessionId)
                                .eq(InterviewAnswer::getUserId, principal.userId()))
                .stream()
                .collect(Collectors.toMap(InterviewAnswer::getQuestionId,
                        InterviewAnswer::getAnswerContent, (first, second) -> second));
        List<QuestionView> views = new ArrayList<>(questions.size());
        for (InterviewQuestion question : questions) {
            String answer = answerMap.get(question.getId());
            views.add(new QuestionView(question.getId(), question.getQuestionOrder(),
                    question.getQuestionContent(), answer != null, answer));
        }
        return views;
    }

    /** 提交答案：同一题已有答案则覆盖，并删除该答案的旧评分，保证改完答案可以重新评分。 */
    @Override
    @Transactional
    public AnswerView submitAnswer(Long sessionId, SubmitAnswerRequest request, JwtPrincipal principal) {
        InterviewSession session = requireSession(sessionId, principal);
        if (session.getStatus() != InterviewStatus.IN_PROGRESS) {
            throw new BizException(ResultCode.CONFLICT, "当前训练已结束，不能继续作答");
        }
        // 题目必须属于当前场次，防止把答案写到其他场次的题目上
        InterviewQuestion question = questionMapper.selectById(request.questionId());
        if (question == null || !sessionId.equals(question.getSessionId())) {
            throw new BizException(ResultCode.NOT_FOUND, "面试问题不存在");
        }

        // 按 (question_id, user_id) 查询：有则更新实现幂等，无则插入
        InterviewAnswer answer = answerMapper.selectOne(
                Wrappers.<InterviewAnswer>lambdaQuery()
                        .eq(InterviewAnswer::getQuestionId, question.getId())
                        .eq(InterviewAnswer::getUserId, principal.userId())
                        .last("LIMIT 1"));
        if (answer == null) {
            answer = new InterviewAnswer();
            answer.setSessionId(sessionId);
            answer.setQuestionId(question.getId());
            answer.setUserId(principal.userId());
            answer.setAnswerContent(request.answerContent().trim());
            answerMapper.insert(answer);
        } else {
            answer.setAnswerContent(request.answerContent().trim());
            answerMapper.updateById(answer);
            // 答案变了，旧评分已失效，删除后允许重新评分
            evaluationMapper.delete(Wrappers.<InterviewEvaluation>lambdaQuery()
                    .eq(InterviewEvaluation::getAnswerId, answer.getId()));
        }
        return new AnswerView(answer.getId(), answer.getQuestionId(),
                answer.getAnswerContent(), answer.getCreatedAt());
    }

    /** 单题评分：校验回答归属 → 已有评分直接返回（幂等）→ 调用评分器 → 落库（并发冲突时返回已有评分）→ 刷新场次状态。 */
    @Override
    @Transactional
    public EvaluationView evaluate(Long sessionId, EvaluateRequest request, JwtPrincipal principal) {
        InterviewSession session = requireSession(sessionId, principal);
        // 回答必须属于该场次且属于本人，双重校验防越权评分
        InterviewAnswer answer = answerMapper.selectById(request.answerId());
        if (answer == null || !sessionId.equals(answer.getSessionId())
                || !principal.userId().equals(answer.getUserId())) {
            throw new BizException(ResultCode.NOT_FOUND, "回答不存在");
        }
        InterviewEvaluation existing = evaluationMapper.selectOne(
                Wrappers.<InterviewEvaluation>lambdaQuery()
                        .eq(InterviewEvaluation::getAnswerId, answer.getId())
                        .last("LIMIT 1"));
        if (existing != null) {
            return toView(existing);
        }

        InterviewQuestion question = questionMapper.selectById(answer.getQuestionId());
        EvaluationResult result = evaluator.evaluate(
                question == null ? "" : question.getQuestionContent(),
                answer.getAnswerContent(),
                session.getSceneType());

        InterviewEvaluation evaluation = new InterviewEvaluation();
        evaluation.setSessionId(sessionId);
        evaluation.setAnswerId(answer.getId());
        evaluation.setLogicScore(result.logicScore());
        evaluation.setCompletenessScore(result.completenessScore());
        evaluation.setExpressionScore(result.expressionScore());
        evaluation.setTotalScore(result.totalScore());
        evaluation.setEvaluation(result.evaluation());
        evaluation.setSuggestions(String.join("\n", result.suggestions()));
        evaluation.setSourceType(result.sourceType());
        evaluation.setModelName(result.modelName());
        try {
            evaluationMapper.insert(evaluation);
        } catch (DuplicateKeyException ex) {
            // 并发评分：另一请求已为该回答写入评分（唯一键 uk_interview_evaluation_answer），
            // 直接返回已存在的评分，避免向前端抛 500。
            InterviewEvaluation conflict = evaluationMapper.selectOne(
                    Wrappers.<InterviewEvaluation>lambdaQuery()
                            .eq(InterviewEvaluation::getAnswerId, answer.getId())
                            .last("LIMIT 1"));
            if (conflict != null) {
                refreshSessionStatus(session);
                return toView(conflict);
            }
            throw ex;
        }

        refreshSessionStatus(session);
        return toView(evaluation);
    }

    /** 报告聚合：把题目、答案、评分按题对齐，统计作答/评分数量并计算四维平均分，建议去重后汇总。 */
    @Override
    public InterviewReportView getReport(Long sessionId, JwtPrincipal principal) {
        InterviewSession session = requireSession(sessionId, principal);
        List<InterviewQuestion> questions = questionMapper.selectList(
                Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, sessionId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));
        List<InterviewAnswer> answers = answerMapper.selectList(
                Wrappers.<InterviewAnswer>lambdaQuery()
                        .eq(InterviewAnswer::getSessionId, sessionId)
                        .eq(InterviewAnswer::getUserId, principal.userId()));
        Map<Long, InterviewAnswer> answerByQuestion = answers.stream()
                .collect(Collectors.toMap(InterviewAnswer::getQuestionId,
                        Function.identity(), (first, second) -> second));
        Map<Long, InterviewEvaluation> evaluationByAnswer = evaluationMapper.selectList(
                        Wrappers.<InterviewEvaluation>lambdaQuery()
                                .eq(InterviewEvaluation::getSessionId, sessionId))
                .stream()
                .collect(Collectors.toMap(InterviewEvaluation::getAnswerId,
                        Function.identity(), (first, second) -> second));

        List<QuestionReportView> items = new ArrayList<>(questions.size());
        Set<String> suggestionSet = new LinkedHashSet<>();
        BigDecimal logicSum = BigDecimal.ZERO;
        BigDecimal completenessSum = BigDecimal.ZERO;
        BigDecimal expressionSum = BigDecimal.ZERO;
        BigDecimal totalSum = BigDecimal.ZERO;
        int evaluatedCount = 0;
        int answeredCount = 0;

        for (InterviewQuestion question : questions) {
            InterviewAnswer answer = answerByQuestion.get(question.getId());
            InterviewEvaluation evaluation = answer == null ? null
                    : evaluationByAnswer.get(answer.getId());
            if (answer != null) {
                answeredCount++;
            }
            if (evaluation != null) {
                evaluatedCount++;
                logicSum = logicSum.add(evaluation.getLogicScore());
                completenessSum = completenessSum.add(evaluation.getCompletenessScore());
                expressionSum = expressionSum.add(evaluation.getExpressionScore());
                totalSum = totalSum.add(evaluation.getTotalScore());
                if (StringUtils.hasText(evaluation.getSuggestions())) {
                    for (String suggestion : evaluation.getSuggestions().split("\n")) {
                        if (StringUtils.hasText(suggestion)) {
                            suggestionSet.add(suggestion.trim());
                        }
                    }
                }
            }
            items.add(new QuestionReportView(
                    question.getId(),
                    question.getQuestionOrder(),
                    question.getQuestionContent(),
                    answer == null ? null : answer.getAnswerContent(),
                    evaluation == null ? null : evaluation.getLogicScore(),
                    evaluation == null ? null : evaluation.getCompletenessScore(),
                    evaluation == null ? null : evaluation.getExpressionScore(),
                    evaluation == null ? null : evaluation.getTotalScore(),
                    evaluation == null ? null : evaluation.getEvaluation(),
                    evaluation == null ? null : evaluation.getSuggestions(),
                    evaluation == null ? null : evaluation.getSourceType().name()));
        }

        return new InterviewReportView(
                session.getId(),
                session.getSceneType().name(),
                session.getPosition(),
                session.getStatus().name(),
                session.getQuestionCount(),
                answeredCount,
                evaluatedCount,
                average(logicSum, evaluatedCount),
                average(completenessSum, evaluatedCount),
                average(expressionSum, evaluatedCount),
                average(totalSum, evaluatedCount),
                new ArrayList<>(suggestionSet),
                items,
                session.getStartedAt(),
                session.getFinishedAt());
    }

    /** 历史分页：只查当前学生的场次，并批量查出这些场次的评分来算平均分，避免逐行查询。 */
    @Override
    public PageResult<SessionListItemView> pageSessions(InterviewQuery query, JwtPrincipal principal) {
        long current = Math.max(1, query.getPage());
        long size = Math.min(200, Math.max(1, query.getSize()));
        LambdaQueryWrapper<InterviewSession> wrapper = Wrappers.<InterviewSession>lambdaQuery()
                .eq(InterviewSession::getUserId, principal.userId())
                .orderByDesc(InterviewSession::getCreatedAt)
                .orderByDesc(InterviewSession::getId);
        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(InterviewSession::getStatus, parseStatus(query.getStatus()));
        }
        if (StringUtils.hasText(query.getSceneType())) {
            wrapper.eq(InterviewSession::getSceneType, parseSceneType(query.getSceneType()));
        }
        Page<InterviewSession> page = sessionMapper.selectPage(new Page<>(current, size), wrapper);

        List<Long> sessionIds = page.getRecords().stream()
                .map(InterviewSession::getId)
                .toList();
        Map<Long, BigDecimal> scoreMap = new HashMap<>();
        if (!sessionIds.isEmpty()) {
            List<InterviewEvaluation> evaluations = evaluationMapper.selectList(
                    Wrappers.<InterviewEvaluation>lambdaQuery()
                            .in(InterviewEvaluation::getSessionId, sessionIds));
            Map<Long, List<BigDecimal>> grouped = evaluations.stream()
                    .collect(Collectors.groupingBy(InterviewEvaluation::getSessionId,
                            Collectors.mapping(InterviewEvaluation::getTotalScore, Collectors.toList())));
            grouped.forEach((sessionId, scores) -> {
                BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                scoreMap.put(sessionId, average(sum, scores.size()));
            });
        }

        List<SessionListItemView> records = page.getRecords().stream()
                .map(session -> new SessionListItemView(
                        session.getId(),
                        session.getSceneType().name(),
                        session.getPosition(),
                        session.getStatus().name(),
                        session.getQuestionCount(),
                        scoreMap.get(session.getId()),
                        session.getCreatedAt(),
                        session.getFinishedAt()))
                .toList();
        return new PageResult<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    /** 刷新场次状态：题目全部作答且全部评分后置为 FINISHED，并给本人发一条“面试完成”通知。 */
    private void refreshSessionStatus(InterviewSession session) {
        Long questionTotal = questionMapper.selectCount(
                Wrappers.<InterviewQuestion>lambdaQuery()
                        .eq(InterviewQuestion::getSessionId, session.getId()));
        if (questionTotal == null || questionTotal == 0) {
            return;
        }
        Long answeredTotal = answerMapper.selectCount(
                Wrappers.<InterviewAnswer>lambdaQuery()
                        .eq(InterviewAnswer::getSessionId, session.getId())
                        .eq(InterviewAnswer::getUserId, session.getUserId()));
        Long evaluatedTotal = evaluationMapper.selectCount(
                Wrappers.<InterviewEvaluation>lambdaQuery()
                        .eq(InterviewEvaluation::getSessionId, session.getId()));
        // 只有“题目数 = 作答数 = 评分数”才算完成，且只通知一次
        if (session.getStatus() != InterviewStatus.FINISHED
                && questionTotal.equals(answeredTotal) && questionTotal.equals(evaluatedTotal)) {
            session.setStatus(InterviewStatus.FINISHED);
            session.setFinishedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
            String position = StringUtils.hasText(session.getPosition()) ? session.getPosition() : "自主训练";
            notificationService.create(session.getUserId(), "INTERVIEW_FINISHED",
                    "AI 面试训练已完成", position + "的评分报告已生成，请查看详细反馈。",
                    "INTERVIEW", session.getId());
        }
    }

    /** 归属校验：场次不存在抛 404，不属于当前学生抛 403，防止越权访问他人训练。 */
    private InterviewSession requireSession(Long sessionId, JwtPrincipal principal) {
        InterviewSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ResultCode.NOT_FOUND, "面试训练不存在");
        }
        if (!principal.userId().equals(session.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权访问他人的面试训练");
        }
        return session;
    }

    /**
     * 解析场景类型，非法值统一转成参数异常，而不是让枚举转换异常直接暴露给前端。
     *
     * @param sceneType 场景字符串，忽略大小写
     * @return 场景枚举：TECH 技术岗 / MANAGEMENT 管理岗 / COMPREHENSIVE 综合素质
     */
    private InterviewSceneType parseSceneType(String sceneType) {
        try {
            return InterviewSceneType.valueOf(sceneType.trim().toUpperCase());
        } catch (RuntimeException ex) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "面试场景不合法，可选值：TECH、MANAGEMENT、COMPREHENSIVE");
        }
    }

    /**
     * 解析训练状态筛选条件。
     *
     * @param status 状态字符串，忽略大小写
     * @return 状态枚举：IN_PROGRESS / FINISHED / ABORTED
     */
    private InterviewStatus parseStatus(String status) {
        try {
            return InterviewStatus.valueOf(status.trim().toUpperCase());
        } catch (RuntimeException ex) {
            throw new BizException(ResultCode.PARAM_INVALID,
                    "训练状态不合法，可选值：IN_PROGRESS、FINISHED、ABORTED");
        }
    }

    /**
     * 计算平均分，保留两位小数。
     *
     * @param sum   分数总和
     * @param count 已评分数量
     * @return 平均分；一条评分都没有时返回 null，避免展示 0 分误导
     */
    private BigDecimal average(BigDecimal sum, int count) {
        if (count == 0) {
            return null;
        }
        return sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    /** 场次实体转视图 */
    private SessionView toView(InterviewSession session) {
        return new SessionView(
                session.getId(),
                session.getSceneType().name(),
                session.getJobId(),
                session.getJobId() == null ? null : session.getPosition(),
                session.getPosition(),
                session.getStatus().name(),
                session.getQuestionCount(),
                session.getStartedAt(),
                session.getFinishedAt(),
                session.getCreatedAt());
    }

    /** 评分实体转视图 */
    private EvaluationView toView(InterviewEvaluation evaluation) {
        return new EvaluationView(
                evaluation.getId(),
                evaluation.getAnswerId(),
                evaluation.getLogicScore(),
                evaluation.getCompletenessScore(),
                evaluation.getExpressionScore(),
                evaluation.getTotalScore(),
                evaluation.getEvaluation(),
                evaluation.getSuggestions(),
                evaluation.getSourceType().name(),
                evaluation.getModelName());
    }
}
