package com.campus.jobagent.modules.job.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobApplication;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.JobStatus;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobApplicationMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.job.vo.JobApplicationReferenceView;
import com.campus.jobagent.modules.job.vo.JobReferenceView;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 岗位模块对外提供的只读查询契约。
 *
 * <p>实习模块（成员4）与 AI 面试模块（成员5）通过本服务按 {@code jobId} 关联岗位，
 * 不需要、也不允许直接查询 {@code job_post}、{@code job_application} 表。
 * 本服务只读，不产生任何岗位或申请数据。</p>
 *
 * <p>可见性与岗位模块列表/详情接口保持一致：学生只能看到已发布岗位；
 * HR 只能看到本人或本企业岗位；辅导员只能看到本人发布的岗位；
 * 院系管理员可只读查看全部岗位；其他角色只能看到已发布岗位。</p>
 */
@Service
public class JobReferenceQueryService {

    private final JobPostMapper jobPostMapper;

    private final JobApplicationMapper jobApplicationMapper;

    private final CompanyRefMapper companyRefMapper;

    private final DataScopeService dataScopeService;

    public JobReferenceQueryService(
            JobPostMapper jobPostMapper,
            JobApplicationMapper jobApplicationMapper,
            CompanyRefMapper companyRefMapper,
            DataScopeService dataScopeService) {
        this.jobPostMapper = jobPostMapper;
        this.jobApplicationMapper = jobApplicationMapper;
        this.companyRefMapper = companyRefMapper;
        this.dataScopeService = dataScopeService;
    }

    /**
     * 读取当前登录主体可见的岗位快照，不可见时抛出明确的业务异常。
     *
     * <p>典型用法：AI 面试创建场次时校验 {@code jobId} 可见并取岗位名称快照；
     * 实习申请按 {@code jobId} 关联来源岗位时校验学生能否看到该岗位。</p>
     *
     * @throws BizException 400 未传 jobId；401 未登录；404 岗位不存在或对当前学生不可见；
     *                      403 岗位存在但当前管理人员无权查看
     */
    @Transactional(readOnly = true)
    public JobReferenceView requireVisibleJob(Long jobId, JwtPrincipal principal) {
        if (jobId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "请指定岗位");
        }
        if (principal == null || principal.userId() == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }
        JobPost job = jobPostMapper.selectById(jobId);
        if (job == null) {
            throw new BizException(ResultCode.NOT_FOUND, "岗位不存在或已删除");
        }
        boolean student = hasRole(principal, RoleCode.STUDENT);
        if (student && job.getStatus() != JobStatus.PUBLISHED) {
            throw new BizException(ResultCode.NOT_FOUND, "岗位不存在或已下架");
        }
        if (!student && !canManage(job, principal) && job.getStatus() != JobStatus.PUBLISHED) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该岗位");
        }
        return toView(job);
    }

    /**
     * 读取当前登录主体可见的岗位快照，不可见时返回 {@link Optional#empty()}。
     * 用于“岗位可选关联”这类允许为空的场景。
     */
    @Transactional(readOnly = true)
    public Optional<JobReferenceView> findVisibleJob(Long jobId, JwtPrincipal principal) {
        if (jobId == null || principal == null || principal.userId() == null) {
            return Optional.empty();
        }
        JobPost job = jobPostMapper.selectById(jobId);
        if (job == null) {
            return Optional.empty();
        }
        boolean student = hasRole(principal, RoleCode.STUDENT);
        boolean visible = student
                ? job.getStatus() == JobStatus.PUBLISHED
                : canManage(job, principal) || job.getStatus() == JobStatus.PUBLISHED;
        return visible ? Optional.of(toView(job)) : Optional.empty();
    }

    /**
     * 按“学生 + 岗位”查询来源岗位申请，供实习模块做关联校验与展示。
     * 命中已撤回记录时同样返回，由调用方按 status 判断。
     */
    @Transactional(readOnly = true)
    public Optional<JobApplicationReferenceView> findStudentApplication(Long studentId, Long jobId) {
        if (studentId == null || jobId == null) {
            return Optional.empty();
        }
        List<JobApplication> applications = jobApplicationMapper.selectList(
                Wrappers.<JobApplication>lambdaQuery()
                        .eq(JobApplication::getStudentId, studentId)
                        .eq(JobApplication::getJobId, jobId)
                        .orderByDesc(JobApplication::getId)
                        .last("LIMIT 1"));
        if (applications.isEmpty()) {
            return Optional.empty();
        }
        JobApplication application = applications.get(0);
        return Optional.of(new JobApplicationReferenceView(
                application.getId(),
                application.getJobId(),
                application.getStudentId(),
                application.getResumeId(),
                application.getResumeVersionNo(),
                application.getStatus() == null ? null : application.getStatus().name(),
                application.getAppliedAt()));
    }

    private JobReferenceView toView(JobPost job) {
        CompanyRef company = job.getCompanyId() == null ? null : companyRefMapper.selectById(job.getCompanyId());
        return new JobReferenceView(
                job.getId(),
                job.getJobName(),
                job.getCompanyId(),
                company == null ? null : company.getCompanyName(),
                job.getPublisherId(),
                job.getJobType(),
                job.getCity(),
                job.getEducationRequirement(),
                job.getStatus() == null ? null : job.getStatus().name(),
                job.getDeadline());
    }

    private boolean canManage(JobPost job, JwtPrincipal principal) {
        if (principal.userId().equals(job.getPublisherId())) {
            return hasRole(principal, RoleCode.HR, RoleCode.COUNSELOR);
        }
        if (hasRole(principal, RoleCode.COLLEGE_ADMIN)) {
            return true;
        }
        return hasRole(principal, RoleCode.HR)
                && job.getCompanyId() != null
                && myCompanyIds(principal.userId()).contains(job.getCompanyId());
    }

    private List<Long> myCompanyIds(Long userId) {
        return List.copyOf(dataScopeService.resolve(userId).companyIds());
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
}
