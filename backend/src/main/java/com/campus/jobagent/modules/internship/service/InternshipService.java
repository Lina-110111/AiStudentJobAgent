package com.campus.jobagent.modules.internship.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.internship.dto.ApprovalRequest;
import com.campus.jobagent.modules.internship.dto.EvaluationRequest;
import com.campus.jobagent.modules.internship.dto.InternshipApplyRequest;
import com.campus.jobagent.modules.internship.dto.InternshipLogRequest;
import com.campus.jobagent.modules.internship.dto.InternshipQuery;
import com.campus.jobagent.modules.internship.dto.LogReviewRequest;
import com.campus.jobagent.modules.internship.vo.EvaluationSummaryView;
import com.campus.jobagent.modules.internship.vo.InternshipActionResultView;
import com.campus.jobagent.modules.internship.vo.InternshipCompanyView;
import com.campus.jobagent.modules.internship.vo.InternshipDetailView;
import com.campus.jobagent.modules.internship.vo.InternshipListItemView;
import com.campus.jobagent.modules.internship.vo.InternshipLogView;
import com.campus.jobagent.security.JwtPrincipal;

import java.util.List;

public interface InternshipService {

    List<InternshipCompanyView> listCompanies();

    PageResult<InternshipListItemView> pageApplications(InternshipQuery query, JwtPrincipal principal);

    InternshipActionResultView createApplication(InternshipApplyRequest request, JwtPrincipal principal);

    InternshipDetailView getDetail(Long id, JwtPrincipal principal);

    InternshipActionResultView updateApplication(Long id, InternshipApplyRequest request, JwtPrincipal principal);

    InternshipActionResultView resubmit(Long id, JwtPrincipal principal);

    InternshipActionResultView approve(Long id, ApprovalRequest request, JwtPrincipal principal);

    InternshipActionResultView returnBack(Long id, ApprovalRequest request, JwtPrincipal principal);

    InternshipActionResultView reject(Long id, ApprovalRequest request, JwtPrincipal principal);

    InternshipActionResultView complete(Long id, JwtPrincipal principal);

    InternshipLogView addLog(Long id, InternshipLogRequest request, JwtPrincipal principal);

    PageResult<InternshipLogView> pageLogs(Long id, long page, long size, JwtPrincipal principal);

    InternshipLogView reviewLog(Long logId, LogReviewRequest request, JwtPrincipal principal);

    EvaluationSummaryView submitEvaluation(Long id, EvaluationRequest request, JwtPrincipal principal);

    EvaluationSummaryView getSummary(Long id, JwtPrincipal principal);
}
