package com.campus.jobagent.modules.job.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.modules.search.service.JobIndexSyncService;
import com.campus.jobagent.modules.job.dto.ApplicationQuery;
import com.campus.jobagent.modules.job.dto.ApplicationStatusRequest;
import com.campus.jobagent.modules.job.dto.JobApplyRequest;
import com.campus.jobagent.modules.job.dto.JobMatchRequest;
import com.campus.jobagent.modules.job.dto.JobPostRequest;
import com.campus.jobagent.modules.job.dto.JobQuery;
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
import com.campus.jobagent.modules.job.vo.JobMatchView;
import com.campus.jobagent.modules.job.vo.JobPostView;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JobServiceImpl implements JobService {

    private static final Set<ApplicationStatus> WITHDRAWABLE =
            EnumSet.of(ApplicationStatus.PENDING, ApplicationStatus.REVIEWING);

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> TRANSITIONS = Map.of(
            ApplicationStatus.PENDING, EnumSet.of(ApplicationStatus.REVIEWING, ApplicationStatus.INTERVIEW,
                    ApplicationStatus.REJECTED),
            ApplicationStatus.REVIEWING, EnumSet.of(ApplicationStatus.INTERVIEW, ApplicationStatus.OFFERED,
                    ApplicationStatus.REJECTED),
            ApplicationStatus.INTERVIEW, EnumSet.of(ApplicationStatus.OFFERED, ApplicationStatus.REJECTED),
            ApplicationStatus.OFFERED, EnumSet.noneOf(ApplicationStatus.class),
            ApplicationStatus.REJECTED, EnumSet.noneOf(ApplicationStatus.class),
            ApplicationStatus.WITHDRAWN, EnumSet.noneOf(ApplicationStatus.class)
    );

    private static final Duration COMPANIES_TTL = Duration.ofMinutes(30);

    private final JobPostMapper jobPostMapper;

    private final JobApplicationMapper jobApplicationMapper;

    private final JobMatchRecordMapper jobMatchRecordMapper;

    private final CompanyRefMapper companyRefMapper;

    private final StudentProfileMapper studentProfileMapper;

    private final SysUserMapper sysUserMapper;

    private final DataScopeService dataScopeService;

    private final JobMatchService jobMatchService;

    private final ResumeReferenceProvider resumeReferenceProvider;

    private final JobIndexSyncService jobIndexSyncService;

    private final RedisCacheService cacheService;

    public JobServiceImpl(
            JobPostMapper jobPostMapper,
            JobApplicationMapper jobApplicationMapper,
            JobMatchRecordMapper jobMatchRecordMapper,
            CompanyRefMapper companyRefMapper,
            StudentProfileMapper studentProfileMapper,
            SysUserMapper sysUserMapper,
            DataScopeService dataScopeService,
            JobMatchService jobMatchService,
            ResumeReferenceProvider resumeReferenceProvider,
            JobIndexSyncService jobIndexSyncService,
            RedisCacheService cacheService) {
        this.jobPostMapper = jobPostMapper;
        this.jobApplicationMapper = jobApplicationMapper;
        this.jobMatchRecordMapper = jobMatchRecordMapper;
        this.companyRefMapper = companyRefMapper;
        this.studentProfileMapper = studentProfileMapper;
        this.sysUserMapper = sysUserMapper;
        this.dataScopeService = dataScopeService;
        this.jobMatchService = jobMatchService;
        this.resumeReferenceProvider = resumeReferenceProvider;
        this.jobIndexSyncService = jobIndexSyncService;
        this.cacheService = cacheService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<JobPostView> pageJobs(JobQuery query, JwtPrincipal principal) {
        boolean student = hasRole(principal, RoleCode.STUDENT);
        boolean mine = Boolean.TRUE.equals(query.getMine());

        var wrapper = Wrappers.<JobPost>lambdaQuery()
                .orderByDesc(JobPost::getCreatedAt)
                .orderByDesc(JobPost::getId);

        if (mine) {
            requireRole(principal, RoleCode.HR, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN);
            applyOwnScope(wrapper, principal);
            if (StringUtils.hasText(query.getStatus())) {
                wrapper.eq(JobPost::getStatus, parseJobStatus(query.getStatus()));
            }
        } else {
            if (StringUtils.hasText(query.getStatus()) && !student) {
                wrapper.eq(JobPost::getStatus, parseJobStatus(query.getStatus()));
            } else {
                wrapper.eq(JobPost::getStatus, JobStatus.PUBLISHED);
            }
        }

        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(inner -> inner.like(JobPost::getJobName, keyword)
                    .or().like(JobPost::getRequirements, keyword)
                    .or().like(JobPost::getJobDescription, keyword));
        }
        if (StringUtils.hasText(query.getCity())) {
            wrapper.eq(JobPost::getCity, query.getCity().trim());
        }
        if (StringUtils.hasText(query.getJobType())) {
            wrapper.eq(JobPost::getJobType, query.getJobType().trim());
        }

        IPage<JobPost> page = jobPostMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        List<JobPostView> views = toJobViews(page.getRecords(), principal);
        return new PageResult<>(views, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostView getJob(Long id, JwtPrincipal principal) {
        JobPost job = requireJob(id);
        boolean student = hasRole(principal, RoleCode.STUDENT);
        if (student && job.getStatus() != JobStatus.PUBLISHED) {
            throw new BizException(ResultCode.NOT_FOUND, "岗位不存在或已下架");
        }
        if (!student && !canManage(job, principal)) {
            // 非管理角色（含学生）只能查看已发布岗位。
            if (job.getStatus() != JobStatus.PUBLISHED) {
                throw new BizException(ResultCode.FORBIDDEN, "无权查看该岗位");
            }
        }
        Map<Long, String> companyNames = companyNameMap(List.of(job.getCompanyId()));
        JobPostView view = toJobView(job, companyNames.get(job.getCompanyId()));
        JobApplication currentApplication = isStudent(principal)
                ? findApplication(id, principal.userId()) : null;
        boolean applied = currentApplication != null
                && currentApplication.getStatus() != ApplicationStatus.WITHDRAWN;
        BigDecimal latestScore = isStudent(principal) ? latestMatchScore(id, principal.userId()) : null;
        return new JobPostView(view.id(), view.companyId(), view.companyName(), view.publisherId(),
                view.jobName(), view.jobType(), view.city(), view.educationRequirement(),
                view.salaryMin(), view.salaryMax(), view.jobDescription(), view.requirements(),
                view.deadline(), view.status(), view.createdAt(), view.updatedAt(), applied, latestScore);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyOption> listCompanies() {
        CompanyOptionCache cached = cacheService.get(
                RedisCacheKeys.jobCompanies(), CompanyOptionCache.class);
        if (cached != null) {
            return cached.companies();
        }
        List<CompanyOption> loaded = companyRefMapper.selectList(Wrappers.<CompanyRef>lambdaQuery()
                        .eq(CompanyRef::getStatus, 1)
                        .orderByAsc(CompanyRef::getId))
                .stream()
                .map(company -> new CompanyOption(company.getId(), company.getCompanyName()))
                .toList();
        cacheService.put(
                RedisCacheKeys.jobCompanies(), new CompanyOptionCache(loaded), COMPANIES_TTL);
        return loaded;
    }

    @Override
    @Transactional
    public JobPostView createJob(JobPostRequest request, JwtPrincipal principal) {
        requireRole(principal, RoleCode.HR, RoleCode.COUNSELOR);
        JobPost job = new JobPost();
        applyRequest(job, request, principal, true);
        job.setPublisherId(principal.userId());
        job.setStatus(resolveStatus(request.status(), JobStatus.DRAFT));
        validateForPublish(job);
        jobPostMapper.insert(job);
        jobIndexSyncService.upsert(job);
        return toJobView(job, companyNameMap(List.of(job.getCompanyId())).get(job.getCompanyId()));
    }

    @Override
    @Transactional
    public JobPostView updateJob(Long id, JobPostRequest request, JwtPrincipal principal) {
        JobPost job = requireJob(id);
        requireManage(job, principal);
        applyRequest(job, request, principal, false);
        if (StringUtils.hasText(request.status())) {
            job.setStatus(resolveStatus(request.status(), job.getStatus()));
        }
        validateForPublish(job);
        job.setUpdatedAt(LocalDateTime.now());
        jobPostMapper.updateById(job);
        jobIndexSyncService.upsert(job);
        return toJobView(job, companyNameMap(List.of(job.getCompanyId())).get(job.getCompanyId()));
    }

    @Override
    @Transactional
    public void deleteJob(Long id, JwtPrincipal principal) {
        JobPost job = requireJob(id);
        requireManage(job, principal);
        jobPostMapper.deleteById(id);
        jobIndexSyncService.delete(id);
    }

    @Override
    @Transactional
    public JobMatchView matchJob(Long id, JobMatchRequest request, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        JobPost job = requireJob(id);
        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new BizException(ResultCode.PARAM_INVALID, "仅可对已发布岗位进行匹配");
        }

        Long resumeId = request == null ? null : request.resumeId();
        StudentProfile profile = studentProfileMapper.selectByUserId(principal.userId());
        Long resumeVersionId = null;
        Integer resumeVersionNo = null;
        String resumeTitle = null;
        JobMatchService.ProfileView view;
        String dataSource;
        if (resumeId != null) {
            ResumeReferenceProvider.ResumeSnapshot resume =
                    resumeReferenceProvider.resolve(resumeId, principal);
            JobMatchService.ProfileView resumeView = JobMatchService.ProfileView.of(resume.content());
            if (resumeView != null) {
                view = resumeView;
                dataSource = resume.describe();
            } else {
                view = JobMatchService.ProfileView.of(profile);
                dataSource = "学生个人档案（简历内容为空，已回退）";
            }
            resumeTitle = resume.title();
            resumeVersionId = resume.versionId();
            resumeVersionNo = resume.versionNo();
        } else {
            view = JobMatchService.ProfileView.of(profile);
            dataSource = "学生个人档案（未选择简历）";
        }

        JobMatchService.MatchOutcome outcome = jobMatchService.analyze(job, view, dataSource);

        JobMatchRecord record = new JobMatchRecord();
        record.setStudentId(principal.userId());
        record.setJobId(job.getId());
        record.setResumeVersionId(resumeVersionId);
        record.setMatchScore(outcome.matchScore());
        record.setMatchReason(outcome.reasonText());
        record.setImprovementSuggestion(outcome.suggestionText());
        record.setSourceType(JobMatchService.SOURCE_TYPE);
        record.setModelName(JobMatchService.MODEL_NAME);
        jobMatchRecordMapper.insert(record);

        String companyName = companyNameMap(List.of(job.getCompanyId())).get(job.getCompanyId());
        return new JobMatchView(
                job.getId(),
                job.getJobName(),
                companyName,
                resumeId,
                resumeTitle,
                resumeVersionId,
                resumeVersionNo,
                outcome.matchScore(),
                outcome.skillMatch(),
                outcome.educationMatch(),
                outcome.intentionMatch(),
                outcome.matchReasons(),
                outcome.improvementSuggestions(),
                JobMatchService.SOURCE_TYPE.name(),
                JobMatchService.MODEL_NAME,
                record.getCreatedAt(),
                outcome.disclaimer());
    }

    @Override
    @Transactional
    public JobApplicationView applyJob(Long id, JobApplyRequest request, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        JobPost job = requireJob(id);
        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new BizException(ResultCode.PARAM_INVALID, "该岗位当前不可申请");
        }
        if (job.getDeadline() != null && job.getDeadline().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.PARAM_INVALID, "该岗位已过申请截止时间");
        }

        // 先校验简历（存在/归属/READY/版本），把投递版本在插入记录前固定下来。
        ResumeReferenceProvider.ResumeSnapshot resume =
                resumeReferenceProvider.resolve(request == null ? null : request.resumeId(), principal);

        JobApplication existing = findApplication(id, principal.userId());
        if (existing != null) {
            if (existing.getStatus() != ApplicationStatus.WITHDRAWN) {
                throw new BizException(ResultCode.CONFLICT, "您已申请过该岗位，请勿重复申请");
            }
            existing.setStatus(ApplicationStatus.PENDING);
            existing.setAppliedAt(LocalDateTime.now());
            existing.setResumeId(resume.resumeId());
            existing.setResumeVersionId(resume.versionId());
            existing.setUpdatedAt(LocalDateTime.now());
            jobApplicationMapper.updateById(existing);
            return buildApplicationViews(List.of(existing)).get(0);
        }

        JobApplication application = new JobApplication();
        application.setJobId(id);
        application.setStudentId(principal.userId());
        application.setResumeId(resume.resumeId());
        application.setResumeVersionId(resume.versionId());
        application.setStatus(ApplicationStatus.PENDING);
        application.setAppliedAt(LocalDateTime.now());
        jobApplicationMapper.insert(application);
        return buildApplicationViews(List.of(application)).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<JobApplicationView> pageApplications(ApplicationQuery query, JwtPrincipal principal) {
        var wrapper = Wrappers.<JobApplication>lambdaQuery()
                .orderByDesc(JobApplication::getAppliedAt)
                .orderByDesc(JobApplication::getId);

        if (isStudent(principal)) {
            wrapper.eq(JobApplication::getStudentId, principal.userId());
        } else if (hasRole(principal, RoleCode.HR)) {
            List<Long> jobIds = manageableJobIds(principal);
            if (jobIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, query.getPage(), query.getSize());
            }
            wrapper.in(JobApplication::getJobId, jobIds);
        } else if (hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN)) {
            Set<Long> accessibleUserIds = dataScopeService.getAccessibleUserIds(principal.userId());
            List<Long> publishedJobIds = jobPostMapper.selectList(
                            Wrappers.<JobPost>lambdaQuery()
                                    .select(JobPost::getId)
                                    .eq(JobPost::getPublisherId, principal.userId()))
                    .stream()
                    .map(JobPost::getId)
                    .toList();
            if (accessibleUserIds.isEmpty() && publishedJobIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, query.getPage(), query.getSize());
            }
            wrapper.and(scope -> {
                if (!accessibleUserIds.isEmpty()) {
                    scope.in(JobApplication::getStudentId, accessibleUserIds);
                }
                if (!publishedJobIds.isEmpty()) {
                    if (!accessibleUserIds.isEmpty()) {
                        scope.or();
                    }
                    scope.in(JobApplication::getJobId, publishedJobIds);
                }
            });
        } else {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看岗位申请");
        }

        if (query.getJobId() != null) {
            wrapper.eq(JobApplication::getJobId, query.getJobId());
        }
        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(JobApplication::getStatus, parseApplicationStatus(query.getStatus()));
        }

        IPage<JobApplication> page = jobApplicationMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        return new PageResult<>(buildApplicationViews(page.getRecords()), page.getTotal(),
                page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional
    public JobApplicationView updateApplicationStatus(Long applicationId, ApplicationStatusRequest request,
                                                      JwtPrincipal principal) {
        JobApplication application = requireApplication(applicationId);
        JobPost job = jobPostMapper.selectById(application.getJobId());
        if (job == null) {
            throw new BizException(ResultCode.NOT_FOUND, "岗位不存在或已删除");
        }
        if (!canManageApplication(application, job, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权处理该岗位申请");
        }

        ApplicationStatus target = request.status();
        if (target == ApplicationStatus.WITHDRAWN) {
            throw new BizException(ResultCode.PARAM_INVALID, "撤回申请请使用学生撤回接口");
        }
        ApplicationStatus current = application.getStatus();
        if (target == current) {
            throw new BizException(ResultCode.CONFLICT, "申请状态未发生变化");
        }
        Set<ApplicationStatus> allowed = TRANSITIONS.getOrDefault(current,
                EnumSet.noneOf(ApplicationStatus.class));
        if (!allowed.contains(target)) {
            throw new BizException(ResultCode.CONFLICT,
                    "不允许从 " + current.name() + " 变更为 " + target.name());
        }
        application.setStatus(target);
        application.setUpdatedAt(LocalDateTime.now());
        jobApplicationMapper.updateById(application);
        return buildApplicationViews(List.of(application)).get(0);
    }

    @Override
    @Transactional
    public JobApplicationView withdrawApplication(Long applicationId, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        JobApplication application = requireApplication(applicationId);
        if (!principal.userId().equals(application.getStudentId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权撤回他人的申请");
        }
        if (!WITHDRAWABLE.contains(application.getStatus())) {
            throw new BizException(ResultCode.CONFLICT, "当前状态不允许撤回申请");
        }
        application.setStatus(ApplicationStatus.WITHDRAWN);
        application.setUpdatedAt(LocalDateTime.now());
        jobApplicationMapper.updateById(application);
        return buildApplicationViews(List.of(application)).get(0);
    }

    private void applyRequest(JobPost job, JobPostRequest request, JwtPrincipal principal, boolean creating) {
        if (StringUtils.hasText(request.jobName())) {
            job.setJobName(request.jobName().trim());
        } else if (creating) {
            throw new BizException(ResultCode.PARAM_INVALID, "岗位名称不能为空");
        }
        if (creating || request.companyId() != null) {
            job.setCompanyId(resolveCompanyId(request.companyId(), principal));
        }
        job.setJobType(trimToNull(request.jobType()));
        job.setCity(trimToNull(request.city()));
        job.setEducationRequirement(trimToNull(request.educationRequirement()));
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        if (request.salaryMin() != null && request.salaryMax() != null
                && request.salaryMin().compareTo(request.salaryMax()) > 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "薪资下限不能大于薪资上限");
        }
        job.setJobDescription(trimToNull(request.jobDescription()));
        job.setRequirements(trimToNull(request.requirements()));
        job.setDeadline(request.deadline());
    }

    private void validateForPublish(JobPost job) {
        if (job.getStatus() == JobStatus.PUBLISHED
                && job.getDeadline() != null
                && job.getDeadline().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.PARAM_INVALID, "已发布岗位的截止时间不能早于当前时间");
        }
    }

    private Long resolveCompanyId(Long requestCompanyId, JwtPrincipal principal) {
        List<Long> boundCompanyIds = myCompanyIds(principal.userId());
        if (hasRole(principal, RoleCode.HR) && boundCompanyIds.isEmpty()) {
            throw new BizException(ResultCode.FORBIDDEN, "当前 HR 账号尚未绑定企业，请先联系管理员绑定");
        }
        Long companyId = requestCompanyId;
        if (companyId == null) {
            if (boundCompanyIds.size() == 1) {
                companyId = boundCompanyIds.get(0);
            } else {
                throw new BizException(ResultCode.PARAM_INVALID, "请选择发布岗位所属企业");
            }
        }
        if (!boundCompanyIds.isEmpty() && !boundCompanyIds.contains(companyId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权以该企业发布岗位");
        }
        CompanyRef company = companyRefMapper.selectById(companyId);
        if (company == null || !Integer.valueOf(1).equals(company.getStatus())) {
            throw new BizException(ResultCode.PARAM_INVALID, "企业不存在或已停用");
        }
        return companyId;
    }

    private JobStatus resolveStatus(String status, JobStatus fallback) {
        if (!StringUtils.hasText(status)) {
            return fallback;
        }
        return parseJobStatus(status);
    }

    private JobStatus parseJobStatus(String status) {
        try {
            return JobStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, "岗位状态取值不合法");
        }
    }

    private ApplicationStatus parseApplicationStatus(String status) {
        try {
            return ApplicationStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, "申请状态取值不合法");
        }
    }

    private JobPost requireJob(Long id) {
        JobPost job = jobPostMapper.selectById(id);
        if (job == null) {
            throw new BizException(ResultCode.NOT_FOUND, "岗位不存在或已删除");
        }
        return job;
    }

    private JobApplication requireApplication(Long id) {
        JobApplication application = jobApplicationMapper.selectById(id);
        if (application == null) {
            throw new BizException(ResultCode.NOT_FOUND, "申请记录不存在");
        }
        return application;
    }

    private JobApplication findApplication(Long jobId, Long studentId) {
        List<JobApplication> applications = jobApplicationMapper.selectList(
                Wrappers.<JobApplication>lambdaQuery()
                        .eq(JobApplication::getJobId, jobId)
                        .eq(JobApplication::getStudentId, studentId)
                        .last("LIMIT 1"));
        return applications.isEmpty() ? null : applications.get(0);
    }

    private BigDecimal latestMatchScore(Long jobId, Long studentId) {
        List<JobMatchRecord> records = jobMatchRecordMapper.selectList(
                Wrappers.<JobMatchRecord>lambdaQuery()
                        .eq(JobMatchRecord::getJobId, jobId)
                        .eq(JobMatchRecord::getStudentId, studentId)
                        .orderByDesc(JobMatchRecord::getId)
                        .last("LIMIT 1"));
        return records.isEmpty() ? null : records.get(0).getMatchScore();
    }

    private void applyOwnScope(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<JobPost> wrapper,
                               JwtPrincipal principal) {
        if (isCollegeAdmin(principal)) {
            return;
        }
        if (hasRole(principal, RoleCode.HR)) {
            List<Long> companyIds = myCompanyIds(principal.userId());
            Long userId = principal.userId();
            if (companyIds.isEmpty()) {
                wrapper.eq(JobPost::getPublisherId, userId);
            } else {
                wrapper.and(inner -> inner.eq(JobPost::getPublisherId, userId)
                        .or().in(JobPost::getCompanyId, companyIds));
            }
            return;
        }
        wrapper.eq(JobPost::getPublisherId, principal.userId());
    }

    private List<Long> manageableJobIds(JwtPrincipal principal) {
        var wrapper = Wrappers.<JobPost>lambdaQuery().select(JobPost::getId);
        if (isCollegeAdmin(principal)) {
            return jobPostMapper.selectList(wrapper).stream().map(JobPost::getId).toList();
        }
        if (hasRole(principal, RoleCode.HR)) {
            List<Long> companyIds = myCompanyIds(principal.userId());
            Long userId = principal.userId();
            if (companyIds.isEmpty()) {
                wrapper.eq(JobPost::getPublisherId, userId);
            } else {
                wrapper.and(inner -> inner.eq(JobPost::getPublisherId, userId)
                        .or().in(JobPost::getCompanyId, companyIds));
            }
        } else {
            wrapper.eq(JobPost::getPublisherId, principal.userId());
        }
        return jobPostMapper.selectList(wrapper).stream().map(JobPost::getId).toList();
    }

    private boolean canManage(JobPost job, JwtPrincipal principal) {
        if (principal.userId().equals(job.getPublisherId())) {
            return hasRole(principal, RoleCode.HR, RoleCode.COUNSELOR);
        }
        return hasRole(principal, RoleCode.HR)
                && job.getCompanyId() != null
                && myCompanyIds(principal.userId()).contains(job.getCompanyId());
    }

    private void requireManage(JobPost job, JwtPrincipal principal) {
        if (!canManage(job, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权管理该岗位");
        }
    }

    private boolean canManageApplication(JobApplication application, JobPost job,
                                         JwtPrincipal principal) {
        if (canManage(job, principal)) {
            return true;
        }
        return hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN)
                && dataScopeService.canAccessStudent(
                        principal.userId(), application.getStudentId());
    }

    private List<Long> myCompanyIds(Long userId) {
        return List.copyOf(dataScopeService.resolve(userId).companyIds());
    }

    private boolean isStudent(JwtPrincipal principal) {
        return hasRole(principal, RoleCode.STUDENT);
    }

    private boolean isCollegeAdmin(JwtPrincipal principal) {
        return hasRole(principal, RoleCode.COLLEGE_ADMIN);
    }

    private boolean hasRole(JwtPrincipal principal, RoleCode... roles) {
        if (principal == null || principal.roleCodes() == null) {
            return false;
        }
        for (RoleCode role : roles) {
            if (principal.roleCodes().contains(role.name())) {
                return true;
            }
        }
        return false;
    }

    private void requireRole(JwtPrincipal principal, RoleCode... roles) {
        if (!hasRole(principal, roles)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权执行该操作");
        }
    }

    private Map<Long, String> companyNameMap(List<Long> companyIds) {
        if (companyIds == null || companyIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> distinctIds = companyIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return companyRefMapper.selectBatchIds(distinctIds).stream()
                .collect(Collectors.toMap(CompanyRef::getId, CompanyRef::getCompanyName,
                        (first, second) -> first));
    }

    private List<JobPostView> toJobViews(List<JobPost> jobs, JwtPrincipal principal) {
        if (jobs.isEmpty()) {
            return List.of();
        }
        Map<Long, String> companyNames =
                companyNameMap(jobs.stream().map(JobPost::getCompanyId).toList());
        return jobs.stream()
                .map(job -> toJobView(job, companyNames.get(job.getCompanyId())))
                .toList();
    }

    private JobPostView toJobView(JobPost job, String companyName) {
        return new JobPostView(
                job.getId(),
                job.getCompanyId(),
                companyName,
                job.getPublisherId(),
                job.getJobName(),
                job.getJobType(),
                job.getCity(),
                job.getEducationRequirement(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getJobDescription(),
                job.getRequirements(),
                job.getDeadline(),
                job.getStatus() == null ? null : job.getStatus().name(),
                job.getCreatedAt(),
                job.getUpdatedAt(),
                false,
                null);
    }

    private List<JobApplicationView> buildApplicationViews(List<JobApplication> applications) {
        if (applications.isEmpty()) {
            return List.of();
        }
        List<Long> jobIds = applications.stream().map(JobApplication::getJobId).distinct().toList();
        Map<Long, JobPost> jobMap = jobPostMapper.selectBatchIds(jobIds).stream()
                .collect(Collectors.toMap(JobPost::getId, Function.identity(), (first, second) -> first));
        List<Long> companyIds = jobMap.values().stream().map(JobPost::getCompanyId).distinct().toList();
        Map<Long, String> companyNames = companyNameMap(companyIds);

        List<Long> studentIds = applications.stream().map(JobApplication::getStudentId).distinct().toList();
        Map<Long, SysUser> userMap = sysUserMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity(), (first, second) -> first));

        Map<Long, String> studentNoCache = new HashMap<>();
        List<JobApplicationView> views = new ArrayList<>();
        for (JobApplication application : applications) {
            JobPost job = jobMap.get(application.getJobId());
            SysUser student = userMap.get(application.getStudentId());
            String studentNo = studentNoCache.computeIfAbsent(application.getStudentId(), userId -> {
                StudentProfile profile = studentProfileMapper.selectByUserId(userId);
                return profile == null ? null : profile.getStudentNo();
            });
            views.add(new JobApplicationView(
                    application.getId(),
                    application.getJobId(),
                    job == null ? "岗位已删除" : job.getJobName(),
                    job == null ? null : companyNames.get(job.getCompanyId()),
                    application.getStudentId(),
                    student == null ? null : student.getRealName(),
                    studentNo,
                    application.getResumeId(),
                    application.getResumeVersionId(),
                    application.getStatus() == null ? null : application.getStatus().name(),
                    application.getAppliedAt(),
                    application.getUpdatedAt()));
        }
        return views;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
