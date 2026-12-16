package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobApplication;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.ApplicationStatus;
import com.campus.jobagent.modules.job.enums.JobStatus;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobApplicationMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.job.vo.JobApplicationReferenceView;
import com.campus.jobagent.modules.job.vo.JobReferenceView;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 跨模块只读岗位查询契约单元测试，不依赖数据库。
 */
@ExtendWith(MockitoExtension.class)
class JobReferenceQueryServiceTest {

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(9L, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");

    @Mock
    private JobPostMapper jobPostMapper;

    @Mock
    private JobApplicationMapper jobApplicationMapper;

    @Mock
    private CompanyRefMapper companyRefMapper;

    @Mock
    private DataScopeService dataScopeService;

    @InjectMocks
    private JobReferenceQueryService jobReferenceQueryService;

    @Test
    void shouldRejectNullJobId() {
        BizException exception = assertThrows(
                BizException.class, () -> jobReferenceQueryService.requireVisibleJob(null, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verifyNoInteractions(jobPostMapper);
    }

    @Test
    void shouldRejectMissingJob() {
        when(jobPostMapper.selectById(eq(999999L))).thenReturn(null);

        BizException exception = assertThrows(
                BizException.class, () -> jobReferenceQueryService.requireVisibleJob(999999L, STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
    }

    @Test
    void shouldHideDraftJobFromStudent() {
        when(jobPostMapper.selectById(eq(5L))).thenReturn(job(JobStatus.DRAFT));

        BizException exception = assertThrows(
                BizException.class, () -> jobReferenceQueryService.requireVisibleJob(5L, STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
        assertFalse(jobReferenceQueryService.findVisibleJob(5L, STUDENT).isPresent());
    }

    @Test
    void shouldReturnReferenceWithCompanyForPublishedJob() {
        when(jobPostMapper.selectById(eq(5L))).thenReturn(job(JobStatus.PUBLISHED));
        when(companyRefMapper.selectById(eq(1L))).thenReturn(company());

        JobReferenceView view = jobReferenceQueryService.requireVisibleJob(5L, STUDENT);

        assertEquals(5L, view.jobId());
        assertEquals("Java 后端开发实习生", view.jobName());
        assertEquals("演示科技", view.companyName());
        assertEquals("PUBLISHED", view.status());
        assertTrue(view.applyable());
    }

    @Test
    void shouldFindStudentApplication() {
        JobApplication application = new JobApplication();
        application.setId(88L);
        application.setJobId(5L);
        application.setStudentId(9L);
        application.setResumeId(2L);
        application.setResumeVersionId(31L);
        application.setStatus(ApplicationStatus.PENDING);
        application.setAppliedAt(LocalDateTime.now());
        when(jobApplicationMapper.selectList(any())).thenReturn(List.of(application));

        Optional<JobApplicationReferenceView> reference =
                jobReferenceQueryService.findStudentApplication(9L, 5L);

        assertTrue(reference.isPresent());
        assertEquals(88L, reference.get().applicationId());
        assertEquals(2L, reference.get().resumeId());
        assertEquals(31L, reference.get().resumeVersionId());
        assertEquals("PENDING", reference.get().status());
    }

    @Test
    void shouldReturnEmptyWhenStudentHasNoApplication() {
        when(jobApplicationMapper.selectList(any())).thenReturn(List.of());

        assertTrue(jobReferenceQueryService.findStudentApplication(9L, 5L).isEmpty());
    }

    private JobPost job(JobStatus status) {
        JobPost job = new JobPost();
        job.setId(5L);
        job.setCompanyId(1L);
        job.setPublisherId(3L);
        job.setJobName("Java 后端开发实习生");
        job.setJobType("实习");
        job.setCity("杭州");
        job.setEducationRequirement("本科");
        job.setStatus(status);
        job.setDeadline(LocalDateTime.now().plusDays(10));
        return job;
    }

    private CompanyRef company() {
        CompanyRef company = new CompanyRef();
        company.setId(1L);
        company.setCompanyName("演示科技");
        return company;
    }
}
