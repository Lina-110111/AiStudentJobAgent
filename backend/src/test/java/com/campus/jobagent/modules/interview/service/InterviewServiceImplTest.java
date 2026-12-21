/*
 * 【AI 面试训练模块】面试业务单元测试
 * 功能：覆盖训练创建、答题、评分与报告的核心规则。
 * 逻辑：验证：创建时按场景落题、答案重复提交幂等并清理旧评分、评分重复调用返回已有结果、并发唯一键冲突不抛 500、报告平均分与建议去重、全部评分后场次置为完成并发送通知、越权访问被拒绝。
 */
package com.campus.jobagent.modules.interview.service;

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
import com.campus.jobagent.modules.interview.enums.EvaluationSourceType;
import com.campus.jobagent.modules.interview.enums.InterviewSceneType;
import com.campus.jobagent.modules.interview.enums.InterviewStatus;
import com.campus.jobagent.modules.interview.mapper.InterviewAnswerMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewEvaluationMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewQuestionMapper;
import com.campus.jobagent.modules.interview.mapper.InterviewSessionMapper;
import com.campus.jobagent.modules.interview.vo.AnswerView;
import com.campus.jobagent.modules.interview.vo.EvaluationView;
import com.campus.jobagent.modules.interview.vo.InterviewReportView;
import com.campus.jobagent.modules.interview.vo.SessionListItemView;
import com.campus.jobagent.modules.interview.vo.SessionView;
import com.campus.jobagent.modules.job.service.JobReferenceQueryService;
import com.campus.jobagent.modules.job.vo.JobReferenceView;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AI 面试训练核心规则单元测试：自主训练、归属校验、状态守卫、评分幂等与并发冲突处理。
 */
@ExtendWith(MockitoExtension.class)
class InterviewServiceImplTest {

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(1L, "student01", "STUDENT", List.of("STUDENT"), "jti-student");

    private static final JwtPrincipal OTHER_STUDENT =
            new JwtPrincipal(2L, "student02", "STUDENT", List.of("STUDENT"), "jti-other");

    @Mock
    private InterviewSessionMapper sessionMapper;

    @Mock
    private InterviewQuestionMapper questionMapper;

    @Mock
    private InterviewAnswerMapper answerMapper;

    @Mock
    private InterviewEvaluationMapper evaluationMapper;

    @Mock
    private InterviewQuestionGenerator questionGenerator;

    @Mock
    private InterviewEvaluator evaluator;

    @Mock
    private JobReferenceQueryService jobReferenceQueryService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private InterviewServiceImpl service;

    @Test
    @DisplayName("不传目标岗位时仍可创建自主面试训练")
    void shouldCreateIndependentTrainingWithoutPosition() {
        when(questionGenerator.generate(InterviewSceneType.TECH, null, 5))
                .thenReturn(List.of("q1", "q2", "q3", "q4", "q5"));

        SessionView view = service.createSession(
                new CreateSessionRequest("TECH", null, null, null), STUDENT);

        assertNull(view.jobId());
        assertNull(view.jobName());
        assertNull(view.position());
        assertEquals("IN_PROGRESS", view.status());
        assertEquals(5, view.questionCount());
        ArgumentCaptor<InterviewSession> sessionCaptor =
                ArgumentCaptor.forClass(InterviewSession.class);
        verify(sessionMapper).insert(sessionCaptor.capture());
        assertEquals(1L, sessionCaptor.getValue().getUserId());
        assertNull(sessionCaptor.getValue().getJobId());
        assertNull(sessionCaptor.getValue().getPosition());
        verify(questionMapper, times(5)).insert(any(InterviewQuestion.class));
        verifyNoInteractions(jobReferenceQueryService);
    }

    @Test
    @DisplayName("目标岗位为空白字符串时按未指定岗位处理")
    void shouldTreatBlankPositionAsIndependentTraining() {
        when(questionGenerator.generate(InterviewSceneType.COMPREHENSIVE, null, 3))
                .thenReturn(List.of("q1", "q2", "q3"));

        SessionView view = service.createSession(
                new CreateSessionRequest("COMPREHENSIVE", "   ", 3, null), STUDENT);

        assertNull(view.position());
        assertEquals(3, view.questionCount());
    }

    @Test
    @DisplayName("目标岗位保存前去除首尾空格作为自主训练岗位名称")
    void shouldTrimPositionBeforeSaving() {
        when(questionGenerator.generate(InterviewSceneType.MANAGEMENT, "后端开发工程师", 3))
                .thenReturn(List.of("q1", "q2", "q3"));

        SessionView view = service.createSession(
                new CreateSessionRequest("MANAGEMENT", "  后端开发工程师  ", 3, null), STUDENT);

        assertEquals("后端开发工程师", view.position());
        assertEquals("MANAGEMENT", view.sceneType());
    }

    @Test
    @DisplayName("关联可见岗位时使用服务端岗位名称快照并忽略客户端岗位文本")
    void shouldCreateJobLinkedTrainingWithServerSideSnapshot() {
        JobReferenceView job = new JobReferenceView(
                8L, "Java 后端开发实习生", 2L, "演示科技", 3L,
                "实习", "杭州", "本科", "PUBLISHED", null);
        when(jobReferenceQueryService.requireVisibleJob(8L, STUDENT)).thenReturn(job);
        when(questionGenerator.generate(InterviewSceneType.TECH, "Java 后端开发实习生", 3))
                .thenReturn(List.of("q1", "q2", "q3"));

        SessionView view = service.createSession(
                new CreateSessionRequest("TECH", "客户端伪造岗位", 3, 8L), STUDENT);

        assertEquals(8L, view.jobId());
        assertEquals("Java 后端开发实习生", view.jobName());
        assertEquals("Java 后端开发实习生", view.position());
        ArgumentCaptor<InterviewSession> sessionCaptor =
                ArgumentCaptor.forClass(InterviewSession.class);
        verify(sessionMapper).insert(sessionCaptor.capture());
        assertEquals(8L, sessionCaptor.getValue().getJobId());
        assertEquals("Java 后端开发实习生", sessionCaptor.getValue().getPosition());
    }

    @Test
    @DisplayName("岗位不可见时不生成题目也不创建面试场次")
    void shouldRejectInvisibleJobBeforeCreatingSession() {
        when(jobReferenceQueryService.requireVisibleJob(8L, STUDENT))
                .thenThrow(new BizException(ResultCode.NOT_FOUND, "岗位不存在或已下架"));

        BizException exception = assertThrows(BizException.class, () -> service.createSession(
                new CreateSessionRequest("TECH", null, 3, 8L), STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
        verifyNoInteractions(sessionMapper, questionMapper, questionGenerator);
    }

    @Test
    @DisplayName("非法面试场景返回 400 且不写库")
    void shouldRejectInvalidSceneType() {
        BizException exception = assertThrows(BizException.class, () -> service.createSession(
                new CreateSessionRequest("INVALID", null, 3, null), STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verifyNoInteractions(sessionMapper, questionMapper, questionGenerator);
    }

    @Test
    @DisplayName("题库未生成题目时返回系统错误且不创建场次")
    void shouldFailWhenNoQuestionGenerated() {
        when(questionGenerator.generate(InterviewSceneType.TECH, null, 5))
                .thenReturn(List.of());

        BizException exception = assertThrows(BizException.class, () -> service.createSession(
                new CreateSessionRequest("TECH", null, null, null), STUDENT));

        assertEquals(ResultCode.SYSTEM_ERROR, exception.getResultCode());
        verifyNoInteractions(sessionMapper);
    }

    @Test
    @DisplayName("查询他人面试场次返回 403")
    void shouldRejectReadingOtherStudentSession() {
        when(sessionMapper.selectById(9L)).thenReturn(session(9L, 2L, InterviewStatus.IN_PROGRESS));

        BizException exception = assertThrows(BizException.class,
                () -> service.getSession(9L, STUDENT));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    @DisplayName("面试场次不存在返回 404")
    void shouldRejectReadingMissingSession() {
        when(sessionMapper.selectById(404L)).thenReturn(null);

        BizException exception = assertThrows(BizException.class,
                () -> service.getSession(404L, STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
    }

    @Test
    @DisplayName("已结束的训练不允许继续作答")
    void shouldRejectAnswerWhenSessionFinished() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.FINISHED));

        BizException exception = assertThrows(BizException.class, () -> service.submitAnswer(
                1L, new SubmitAnswerRequest(11L, "回答"), STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
        verifyNoInteractions(questionMapper, answerMapper);
    }

    @Test
    @DisplayName("使用其他场次的题目作答返回 404")
    void shouldRejectQuestionFromAnotherSession() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.IN_PROGRESS));
        InterviewQuestion question = new InterviewQuestion();
        question.setId(11L);
        question.setSessionId(2L);
        when(questionMapper.selectById(11L)).thenReturn(question);

        BizException exception = assertThrows(BizException.class, () -> service.submitAnswer(
                1L, new SubmitAnswerRequest(11L, "回答"), STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
        verifyNoInteractions(answerMapper);
    }

    @Test
    @DisplayName("重复作答覆盖原回答并清除旧评分")
    void shouldUpdateAnswerAndDropStaleEvaluation() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.IN_PROGRESS));
        InterviewQuestion question = new InterviewQuestion();
        question.setId(11L);
        question.setSessionId(1L);
        when(questionMapper.selectById(11L)).thenReturn(question);
        InterviewAnswer existing = new InterviewAnswer();
        existing.setId(21L);
        existing.setSessionId(1L);
        existing.setQuestionId(11L);
        existing.setUserId(1L);
        existing.setAnswerContent("旧回答");
        when(answerMapper.selectOne(any())).thenReturn(existing);

        AnswerView view = service.submitAnswer(
                1L, new SubmitAnswerRequest(11L, "  新回答  "), STUDENT);

        assertEquals(21L, view.id());
        assertEquals("新回答", view.answerContent());
        verify(answerMapper).updateById(existing);
        verify(answerMapper, never()).insert(any(InterviewAnswer.class));
        verify(evaluationMapper).delete(any());
    }

    @Test
    @DisplayName("重复点击评分直接返回已有评分且不再调用模型")
    void shouldReturnExistingEvaluationWithoutCallingAi() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.IN_PROGRESS));
        InterviewAnswer answer = answer(31L, 1L, 1L);
        when(answerMapper.selectById(31L)).thenReturn(answer);
        InterviewEvaluation existing = evaluation(71L, 31L);
        when(evaluationMapper.selectOne(any())).thenReturn(existing);

        EvaluationView view = service.evaluate(1L, new EvaluateRequest(31L), STUDENT);

        assertEquals(71L, view.evaluationId());
        assertEquals("已有评价", view.evaluation());
        verifyNoInteractions(evaluator);
        verify(evaluationMapper, never()).insert(any(InterviewEvaluation.class));
    }

    @Test
    @DisplayName("并发评分触发唯一键冲突时返回已存在评分而不是 500")
    void shouldReturnConflictEvaluationWhenConcurrentInsertFails() {
        InterviewSession session = session(1L, 1L, InterviewStatus.IN_PROGRESS);
        when(sessionMapper.selectById(1L)).thenReturn(session);
        when(answerMapper.selectById(31L)).thenReturn(answer(31L, 1L, 1L));
        InterviewEvaluation conflict = evaluation(72L, 31L);
        when(evaluationMapper.selectOne(any())).thenReturn(null, conflict);
        when(evaluator.evaluate(any(), any(), any())).thenReturn(new EvaluationResult(
                new BigDecimal("80.00"), new BigDecimal("70.00"), new BigDecimal("75.00"),
                new BigDecimal("75.50"), "AI 评价", List.of("建议"), EvaluationSourceType.AI,
                "deepseek-chat"));
        when(evaluationMapper.insert(any(InterviewEvaluation.class)))
                .thenThrow(new DuplicateKeyException("uk_interview_evaluation_answer"));
        when(questionMapper.selectCount(any())).thenReturn(1L);
        when(answerMapper.selectCount(any())).thenReturn(1L);
        when(evaluationMapper.selectCount(any())).thenReturn(1L);

        EvaluationView view = service.evaluate(1L, new EvaluateRequest(31L), STUDENT);

        assertEquals(72L, view.evaluationId());
        assertEquals("已有评价", view.evaluation());
        verify(sessionMapper).updateById(session);
        assertEquals(InterviewStatus.FINISHED, session.getStatus());
        verify(notificationService).create(1L, "INTERVIEW_FINISHED", "AI 面试训练已完成",
                "后端开发工程师的评分报告已生成，请查看详细反馈。", "INTERVIEW", 1L);
    }

    @Test
    @DisplayName("给他人回答评分返回 404")
    void shouldRejectEvaluatingOtherStudentAnswer() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.IN_PROGRESS));
        when(answerMapper.selectById(31L)).thenReturn(answer(31L, 1L, 2L));

        BizException exception = assertThrows(BizException.class,
                () -> service.evaluate(1L, new EvaluateRequest(31L), STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
        verifyNoInteractions(evaluator);
    }

    @Test
    @DisplayName("报告按已评分题目计算平均分并去重改进建议")
    void shouldAggregateReportScoresAndSuggestions() {
        when(sessionMapper.selectById(1L)).thenReturn(session(1L, 1L, InterviewStatus.FINISHED));
        InterviewQuestion first = new InterviewQuestion();
        first.setId(11L);
        first.setSessionId(1L);
        first.setQuestionOrder(1);
        first.setQuestionContent("问题一");
        InterviewQuestion second = new InterviewQuestion();
        second.setId(12L);
        second.setSessionId(1L);
        second.setQuestionOrder(2);
        second.setQuestionContent("问题二");
        when(questionMapper.selectList(any())).thenReturn(List.of(first, second));
        InterviewAnswer firstAnswer = answer(31L, 1L, 1L);
        InterviewAnswer secondAnswer = answer(32L, 1L, 1L);
        secondAnswer.setQuestionId(12L);
        when(answerMapper.selectList(any())).thenReturn(List.of(firstAnswer, secondAnswer));
        InterviewEvaluation low = evaluation(71L, 31L);
        InterviewEvaluation high = evaluation(72L, 32L);
        high.setTotalScore(new BigDecimal("80.00"));
        when(evaluationMapper.selectList(any())).thenReturn(List.of(low, high));

        InterviewReportView report = service.getReport(1L, STUDENT);

        assertEquals(2, report.answeredCount());
        assertEquals(2, report.evaluatedCount());
        assertEquals(0, report.totalScore().compareTo(new BigDecimal("75.00")));
        assertEquals(1, report.suggestions().size());
        assertEquals(2, report.questions().size());
    }

    @Test
    @DisplayName("历史分页参数越界时收敛到第 1 页、每页最多 200 条")
    void shouldClampPageParameters() {
        InterviewQuery query = new InterviewQuery();
        query.setPage(0);
        query.setSize(1000);
        ArgumentCaptor<Page<InterviewSession>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        when(sessionMapper.selectPage(pageCaptor.capture(), any())).thenReturn(new Page<>());

        PageResult<SessionListItemView> result = service.pageSessions(query, STUDENT);

        assertEquals(1L, pageCaptor.getValue().getCurrent());
        assertEquals(200L, pageCaptor.getValue().getSize());
        assertTrue(result.records().isEmpty());
    }

    private InterviewSession session(Long id, Long userId, InterviewStatus status) {
        InterviewSession session = new InterviewSession();
        session.setId(id);
        session.setUserId(userId);
        session.setSceneType(InterviewSceneType.TECH);
        session.setStatus(status);
        session.setQuestionCount(1);
        session.setPosition("后端开发工程师");
        return session;
    }

    private InterviewAnswer answer(Long id, Long sessionId, Long userId) {
        InterviewAnswer answer = new InterviewAnswer();
        answer.setId(id);
        answer.setSessionId(sessionId);
        answer.setQuestionId(11L);
        answer.setUserId(userId);
        answer.setAnswerContent("回答内容");
        return answer;
    }

    private InterviewEvaluation evaluation(Long id, Long answerId) {
        InterviewEvaluation evaluation = new InterviewEvaluation();
        evaluation.setId(id);
        evaluation.setSessionId(1L);
        evaluation.setAnswerId(answerId);
        evaluation.setLogicScore(new BigDecimal("70.00"));
        evaluation.setCompletenessScore(new BigDecimal("70.00"));
        evaluation.setExpressionScore(new BigDecimal("70.00"));
        evaluation.setTotalScore(new BigDecimal("70.00"));
        evaluation.setEvaluation("已有评价");
        evaluation.setSuggestions("建议补充一个具体案例");
        evaluation.setSourceType(EvaluationSourceType.RULE);
        return evaluation;
    }
}
