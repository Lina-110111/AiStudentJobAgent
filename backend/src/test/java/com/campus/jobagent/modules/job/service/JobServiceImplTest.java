package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.modules.job.dto.JobApplyRequest;
import com.campus.jobagent.modules.job.dto.JobMatchRequest;
import com.campus.jobagent.modules.job.dto.JobPostRequest;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobApplication;
import com.campus.jobagent.modules.job.entity.JobMatchRecord;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.ApplicationStatus;
import com.campus.jobagent.modules.job.enums.JobStatus;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobApplicationMapper;
import com.campus.jobagent.modules.job.mapper.JobMatchRecordMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.job.vo.CompanyOption;
import com.campus.jobagent.modules.job.vo.CompanyOptionCache;
import com.campus.jobagent.modules.job.vo.JobApplicationView;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.search.service.JobIndexSyncService;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceImplTest {

    @Mock
    private JobPostMapper jobPostMapper;

    @Mock
    private JobApplicationMapper jobApplicationMapper;

    @Mock
    private JobMatchRecordMapper jobMatchRecordMapper;

    @Mock
    private CompanyRefMapper companyRefMapper;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private DataScopeService dataScopeService;

    @Mock
    private JobMatchService jobMatchService;

    @Mock
    private ResumeReferenceProvider resumeReferenceProvider;

    @Mock
    private JobIndexSyncService jobIndexSyncService;

    @Mock
    private RedisCacheService cacheService;

    @InjectMocks
    private JobServiceImpl jobService;

    @Test
    void shouldRejectHrWithoutCompanyBindingWhenCreatingJob() {
        JwtPrincipal principal = new JwtPrincipal(
                1002L, "hr01", "HR", List.of("HR"), "test-jti");
        when(dataScopeService.resolve(1002L)).thenReturn(new DataScopeSnapshot(
                1002L, Set.of("HR"), Set.of(1002L), Set.of(), Set.of(), Set.of()));
        JobPostRequest request = new JobPostRequest(
                1L, "Java 开发实习生", null, null, null,
                null, null, null, null, null, "DRAFT");

        BizException exception = assertThrows(
                BizException.class, () -> jobService.createJob(request, principal));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
        assertTrue(exception.getMessage().contains("尚未绑定企业"));
        verifyNoInteractions(companyRefMapper, jobPostMapper);
    }

    @Test
    void shouldBindResumeVersionWhenApplying() {
        JwtPrincipal student = new JwtPrincipal(9L, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");
        JobPost job = publishedJob();
        when(jobPostMapper.selectById(5L)).thenReturn(job);
        when(resumeReferenceProvider.resolve(eq(2L), any())).thenReturn(snapshot(2L, 9L, 3));
        when(jobApplicationMapper.selectList(any())).thenReturn(List.of());
        when(jobApplicationMapper.insert(any(JobApplication.class))).thenReturn(1);
        stubApplicationViewDependencies(job);

        JobApplicationView view = jobService.applyJob(5L, new JobApplyRequest(2L), student);

        ArgumentCaptor<JobApplication> captor = ArgumentCaptor.forClass(JobApplication.class);
        verify(jobApplicationMapper).insert(captor.capture());
        assertEquals(2L, captor.getValue().getResumeId());
        assertEquals(31L, captor.getValue().getResumeVersionId());
        assertEquals(ApplicationStatus.PENDING, captor.getValue().getStatus());
        assertEquals("PENDING", view.status());
        assertEquals(31L, view.resumeVersionId());
    }

    @Test
    void shouldRejectDuplicateApplication() {
        JwtPrincipal student = new JwtPrincipal(9L, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");
        JobApplication existing = new JobApplication();
        existing.setId(88L);
        existing.setJobId(5L);
        existing.setStudentId(9L);
        existing.setStatus(ApplicationStatus.PENDING);
        when(jobPostMapper.selectById(5L)).thenReturn(publishedJob());
        when(resumeReferenceProvider.resolve(eq(2L), any())).thenReturn(snapshot(2L, 9L, 3));
        when(jobApplicationMapper.selectList(any())).thenReturn(List.of(existing));

        BizException exception = assertThrows(
                BizException.class, () -> jobService.applyJob(5L, new JobApplyRequest(2L), student));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
        verify(jobApplicationMapper, never()).insert(any(JobApplication.class));
    }

    @Test
    void shouldUseResumeContentWhenMatching() {
        JwtPrincipal student = new JwtPrincipal(9L, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");
        JobPost job = publishedJob();
        when(jobPostMapper.selectById(5L)).thenReturn(job);
        when(resumeReferenceProvider.resolve(eq(2L), any())).thenReturn(snapshot(2L, 9L, 3));
        when(jobMatchService.analyze(any(JobPost.class), any(), any())).thenReturn(new JobMatchService.MatchOutcome(
                new BigDecimal("80.00"), "技能命中 3 项", "学历满足", "意向匹配",
                List.of("综合匹配度 80.00 分"), List.of()));
        when(jobMatchRecordMapper.insert(any(JobMatchRecord.class))).thenReturn(1);
        when(companyRefMapper.selectBatchIds(any())).thenReturn(List.of(company(1L, "演示科技")));

        jobService.matchJob(5L, new JobMatchRequest(2L), student);

        ArgumentCaptor<String> dataSource = ArgumentCaptor.forClass(String.class);
        verify(jobMatchService).analyze(any(JobPost.class), any(), dataSource.capture());
        assertTrue(dataSource.getValue().contains("第 3 版"));
    }

    @Test
    void shouldLoadAndCacheCompaniesWithConcreteWrapperOnMiss() {
        String key = RedisCacheKeys.jobCompanies();
        when(cacheService.get(eq(key), eq(CompanyOptionCache.class))).thenReturn(null);
        when(companyRefMapper.selectList(any()))
                .thenReturn(List.of(company(1L, "演示科技"), company(2L, "测试企业")));

        List<CompanyOption> result = jobService.listCompanies();

        assertEquals(2, result.size());
        assertEquals("演示科技", result.get(0).companyName());
        ArgumentCaptor<CompanyOptionCache> captor =
                ArgumentCaptor.forClass(CompanyOptionCache.class);
        verify(cacheService).put(eq(key), captor.capture(), eq(Duration.ofMinutes(30)));
        assertEquals(result, captor.getValue().companies());
        verify(companyRefMapper, times(1)).selectList(any());
    }

    @Test
    void secondInstanceShouldHitSharedCacheWithoutDatabaseOrRewrite() {
        String key = RedisCacheKeys.jobCompanies();
        AtomicReference<CompanyOptionCache> sharedCache = new AtomicReference<>();
        when(cacheService.get(eq(key), eq(CompanyOptionCache.class)))
                .thenAnswer(invocation -> sharedCache.get());
        doAnswer(invocation -> {
            sharedCache.set(invocation.getArgument(1, CompanyOptionCache.class));
            return null;
        }).when(cacheService).put(eq(key), any(CompanyOptionCache.class), any(Duration.class));
        when(companyRefMapper.selectList(any())).thenReturn(List.of(company(1L, "演示科技")));
        JobServiceImpl firstInstance = newJobService();
        JobServiceImpl secondInstance = newJobService();

        List<CompanyOption> first = firstInstance.listCompanies();
        List<CompanyOption> second = secondInstance.listCompanies();

        assertEquals(first, second);
        verify(companyRefMapper, times(1)).selectList(any());
        verify(cacheService, times(1))
                .put(eq(key), any(CompanyOptionCache.class), any(Duration.class));
    }

    @Test
    void cacheInvalidationShouldReloadLatestCompaniesFromDatabase() {
        String key = RedisCacheKeys.jobCompanies();
        AtomicReference<CompanyOptionCache> sharedCache = new AtomicReference<>();
        when(cacheService.get(eq(key), eq(CompanyOptionCache.class)))
                .thenAnswer(invocation -> sharedCache.get());
        doAnswer(invocation -> {
            sharedCache.set(invocation.getArgument(1, CompanyOptionCache.class));
            return null;
        }).when(cacheService).put(eq(key), any(CompanyOptionCache.class), any(Duration.class));
        when(companyRefMapper.selectList(any()))
                .thenReturn(List.of(company(1L, "旧企业")))
                .thenReturn(List.of(company(1L, "新企业")));
        JobServiceImpl instance = newJobService();

        assertEquals("旧企业", instance.listCompanies().get(0).companyName());
        sharedCache.set(null);
        assertEquals("新企业", instance.listCompanies().get(0).companyName());

        verify(companyRefMapper, times(2)).selectList(any());
        verify(cacheService, times(2))
                .put(eq(key), any(CompanyOptionCache.class), any(Duration.class));
    }

    @Test
    void concreteCompanyCachePayloadShouldRoundTripWithConfiguredSerializer() {
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer();
        CompanyOptionCache original = new CompanyOptionCache(
                List.of(new CompanyOption(1L, "演示科技")));

        byte[] bytes = serializer.serialize(original);
        Object restored = serializer.deserialize(bytes);

        assertEquals(original, restored);
    }

    private JobPost publishedJob() {
        JobPost job = new JobPost();
        job.setId(5L);
        job.setCompanyId(1L);
        job.setJobName("Java 后端开发实习生");
        job.setStatus(JobStatus.PUBLISHED);
        job.setDeadline(LocalDateTime.now().plusDays(10));
        return job;
    }

    private ResumeReferenceProvider.ResumeSnapshot snapshot(Long resumeId, Long userId, Integer versionNo) {
        return new ResumeReferenceProvider.ResumeSnapshot(
                resumeId, userId, "Java后端开发简历", "READY", 31L, versionNo,
                new ResumeContent("CLASSIC", null, List.of(), List.of(), List.of(),
                        List.of("Java", "Spring Boot", "MySQL"), "熟悉后端开发"));
    }

    private CompanyRef company(Long id, String name) {
        CompanyRef company = new CompanyRef();
        company.setId(id);
        company.setCompanyName(name);
        return company;
    }

    private JobServiceImpl newJobService() {
        return new JobServiceImpl(
                jobPostMapper,
                jobApplicationMapper,
                jobMatchRecordMapper,
                companyRefMapper,
                studentProfileMapper,
                sysUserMapper,
                dataScopeService,
                jobMatchService,
                resumeReferenceProvider,
                jobIndexSyncService,
                cacheService);
    }

    private void stubApplicationViewDependencies(JobPost job) {
        when(jobPostMapper.selectBatchIds(any())).thenReturn(List.of(job));
        when(companyRefMapper.selectBatchIds(any())).thenReturn(List.of(company(1L, "演示科技")));
        SysUser student = new SysUser();
        student.setId(9L);
        student.setUsername("student_demo");
        student.setRealName("演示学生");
        when(sysUserMapper.selectBatchIds(any())).thenReturn(List.of(student));
        StudentProfile profile = new StudentProfile();
        profile.setUserId(9L);
        profile.setStudentNo("20220001");
        when(studentProfileMapper.selectByUserId(9L)).thenReturn(profile);
    }
}
