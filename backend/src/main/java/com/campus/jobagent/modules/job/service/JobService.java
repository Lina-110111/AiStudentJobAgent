package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.job.dto.ApplicationQuery;
import com.campus.jobagent.modules.job.dto.ApplicationStatusRequest;
import com.campus.jobagent.modules.job.dto.JobApplyRequest;
import com.campus.jobagent.modules.job.dto.JobMatchRequest;
import com.campus.jobagent.modules.job.dto.JobPostRequest;
import com.campus.jobagent.modules.job.dto.JobQuery;
import com.campus.jobagent.modules.job.vo.CompanyOption;
import com.campus.jobagent.modules.job.vo.JobApplicationView;
import com.campus.jobagent.modules.job.vo.JobMatchView;
import com.campus.jobagent.modules.job.vo.JobPostView;
import com.campus.jobagent.security.JwtPrincipal;

import java.util.List;

public interface JobService {

    PageResult<JobPostView> pageJobs(JobQuery query, JwtPrincipal principal);

    JobPostView getJob(Long id, JwtPrincipal principal);

    List<CompanyOption> listCompanies();

    JobPostView createJob(JobPostRequest request, JwtPrincipal principal);

    JobPostView updateJob(Long id, JobPostRequest request, JwtPrincipal principal);

    void deleteJob(Long id, JwtPrincipal principal);

    JobMatchView matchJob(Long id, JobMatchRequest request, JwtPrincipal principal);

    JobApplicationView applyJob(Long id, JobApplyRequest request, JwtPrincipal principal);

    PageResult<JobApplicationView> pageApplications(ApplicationQuery query, JwtPrincipal principal);

    JobApplicationView updateApplicationStatus(Long applicationId, ApplicationStatusRequest request,
                                               JwtPrincipal principal);

    JobApplicationView withdrawApplication(Long applicationId, JwtPrincipal principal);
}
