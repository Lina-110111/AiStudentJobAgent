/*
 * 【AI 面试训练模块】面试训练业务接口
 * 功能：声明训练创建、查询、答题、评分与报告等方法签名。
 * 逻辑：由 InterviewServiceImpl 实现，Controller 只依赖接口，便于测试替换。
 */
package com.campus.jobagent.modules.interview.service;

import com.campus.jobagent.modules.interview.dto.CreateSessionRequest;
import com.campus.jobagent.modules.interview.dto.EvaluateRequest;
import com.campus.jobagent.modules.interview.dto.InterviewQuery;
import com.campus.jobagent.modules.interview.dto.SubmitAnswerRequest;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.interview.vo.AnswerView;
import com.campus.jobagent.modules.interview.vo.EvaluationView;
import com.campus.jobagent.modules.interview.vo.InterviewReportView;
import com.campus.jobagent.modules.interview.vo.QuestionView;
import com.campus.jobagent.modules.interview.vo.SessionListItemView;
import com.campus.jobagent.modules.interview.vo.SessionView;
import com.campus.jobagent.security.JwtPrincipal;

import java.util.List;

/**
 * AI 面试训练模块业务接口。
 */
public interface InterviewService {

    SessionView createSession(CreateSessionRequest request, JwtPrincipal principal);

    SessionView getSession(Long sessionId, JwtPrincipal principal);

    List<QuestionView> listQuestions(Long sessionId, JwtPrincipal principal);

    AnswerView submitAnswer(Long sessionId, SubmitAnswerRequest request, JwtPrincipal principal);

    EvaluationView evaluate(Long sessionId, EvaluateRequest request, JwtPrincipal principal);

    InterviewReportView getReport(Long sessionId, JwtPrincipal principal);

    PageResult<SessionListItemView> pageSessions(InterviewQuery query, JwtPrincipal principal);
}
