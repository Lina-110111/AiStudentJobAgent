package com.campus.jobagent.modules.internship.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.internship.dto.ApprovalRequest;
import com.campus.jobagent.modules.internship.dto.EvaluationRequest;
import com.campus.jobagent.modules.internship.dto.InternshipApplyRequest;
import com.campus.jobagent.modules.internship.dto.InternshipLogRequest;
import com.campus.jobagent.modules.internship.dto.InternshipQuery;
import com.campus.jobagent.modules.internship.dto.LogReviewRequest;
import com.campus.jobagent.modules.internship.entity.InternshipApplication;
import com.campus.jobagent.modules.internship.entity.InternshipEvaluation;
import com.campus.jobagent.modules.internship.entity.InternshipLog;
import com.campus.jobagent.modules.internship.entity.WorkflowApprovalRecord;
import com.campus.jobagent.modules.internship.entity.WorkflowDefinition;
import com.campus.jobagent.modules.internship.entity.WorkflowInstance;
import com.campus.jobagent.modules.internship.entity.WorkflowNode;
import com.campus.jobagent.modules.internship.enums.ApprovalAction;
import com.campus.jobagent.modules.internship.enums.EvaluationType;
import com.campus.jobagent.modules.internship.enums.InternshipStatus;
import com.campus.jobagent.modules.internship.enums.WorkflowStatus;
import com.campus.jobagent.modules.internship.mapper.CounselorClassMapper;
import com.campus.jobagent.modules.internship.mapper.InternshipApplicationMapper;
import com.campus.jobagent.modules.internship.mapper.InternshipEvaluationMapper;
import com.campus.jobagent.modules.internship.mapper.InternshipLogMapper;
import com.campus.jobagent.modules.internship.mapper.OrgInfoMapper;
import com.campus.jobagent.modules.internship.mapper.WorkflowApprovalRecordMapper;
import com.campus.jobagent.modules.internship.mapper.WorkflowDefinitionMapper;
import com.campus.jobagent.modules.internship.mapper.WorkflowInstanceMapper;
import com.campus.jobagent.modules.internship.mapper.WorkflowNodeMapper;
import com.campus.jobagent.modules.internship.vo.ApprovalRecordView;
import com.campus.jobagent.modules.internship.vo.EvaluationItemView;
import com.campus.jobagent.modules.internship.vo.EvaluationSummaryView;
import com.campus.jobagent.modules.internship.vo.InternshipActionResultView;
import com.campus.jobagent.modules.internship.vo.InternshipActionsView;
import com.campus.jobagent.modules.internship.vo.InternshipCompanyView;
import com.campus.jobagent.modules.internship.vo.InternshipDetailView;
import com.campus.jobagent.modules.internship.vo.InternshipListItemView;
import com.campus.jobagent.modules.internship.vo.InternshipLogView;
import com.campus.jobagent.modules.internship.vo.WorkflowNodeView;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.JobStatus;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.CompanyUserMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InternshipServiceImpl implements InternshipService {

    private static final String PROCESS_CODE = "INTERNSHIP_APPROVAL";

    private static final String BUSINESS_TYPE = "INTERNSHIP";

    private static final String NODE_COMPANY = "COMPANY_REVIEW";

    private static final String NODE_COUNSELOR = "COUNSELOR_REVIEW";

    private static final String NODE_COLLEGE = "COLLEGE_REVIEW";

    private static final String NODE_END = "END";

    private static final int MAX_DAYS = 365;

    private final InternshipApplicationMapper applicationMapper;

    private final WorkflowDefinitionMapper definitionMapper;

    private final WorkflowInstanceMapper instanceMapper;

    private final WorkflowNodeMapper nodeMapper;

    private final WorkflowApprovalRecordMapper approvalRecordMapper;

    private final InternshipLogMapper logMapper;

    private final InternshipEvaluationMapper evaluationMapper;

    private final CounselorClassMapper counselorClassMapper;

    private final OrgInfoMapper orgInfoMapper;

    private final StudentProfileMapper studentProfileMapper;

    private final SysUserMapper sysUserMapper;

    private final DataScopeService dataScopeService;

    private final CompanyRefMapper companyRefMapper;

    private final JobPostMapper jobPostMapper;

    private final CompanyUserMapper companyUserMapper;

    private final NotificationService notificationService;

    @Value("${app.internship.evaluation-weight.company:0.5}")
    private BigDecimal weightCompany = new BigDecimal("0.5");

    @Value("${app.internship.evaluation-weight.school:0.3}")
    private BigDecimal weightSchool = new BigDecimal("0.3");

    @Value("${app.internship.evaluation-weight.student:0.2}")
    private BigDecimal weightStudent = new BigDecimal("0.2");

    public InternshipServiceImpl(
            InternshipApplicationMapper applicationMapper,
            WorkflowDefinitionMapper definitionMapper,
            WorkflowInstanceMapper instanceMapper,
            WorkflowNodeMapper nodeMapper,
            WorkflowApprovalRecordMapper approvalRecordMapper,
            InternshipLogMapper logMapper,
            InternshipEvaluationMapper evaluationMapper,
            CounselorClassMapper counselorClassMapper,
            OrgInfoMapper orgInfoMapper,
            StudentProfileMapper studentProfileMapper,
            SysUserMapper sysUserMapper,
            DataScopeService dataScopeService,
            CompanyRefMapper companyRefMapper,
            JobPostMapper jobPostMapper,
            CompanyUserMapper companyUserMapper,
            NotificationService notificationService) {
        this.applicationMapper = applicationMapper;
        this.definitionMapper = definitionMapper;
        this.instanceMapper = instanceMapper;
        this.nodeMapper = nodeMapper;
        this.approvalRecordMapper = approvalRecordMapper;
        this.logMapper = logMapper;
        this.evaluationMapper = evaluationMapper;
        this.counselorClassMapper = counselorClassMapper;
        this.orgInfoMapper = orgInfoMapper;
        this.studentProfileMapper = studentProfileMapper;
        this.sysUserMapper = sysUserMapper;
        this.dataScopeService = dataScopeService;
        this.companyRefMapper = companyRefMapper;
        this.jobPostMapper = jobPostMapper;
        this.companyUserMapper = companyUserMapper;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternshipCompanyView> listCompanies() {
        return companyRefMapper.selectList(Wrappers.<CompanyRef>lambdaQuery()
                        .eq(CompanyRef::getStatus, 1)
                        .orderByAsc(CompanyRef::getId))
                .stream()
                .map(company -> new InternshipCompanyView(company.getId(), company.getCompanyName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<InternshipListItemView> pageApplications(InternshipQuery query, JwtPrincipal principal) {
        if (principal == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        long pageNo = Math.max(query.getPage(), 1);
        long pageSize = Math.min(Math.max(query.getSize(), 1), 200);
        boolean onlyMine = Boolean.TRUE.equals(query.getOnlyMine());

        var wrapper = Wrappers.<InternshipApplication>lambdaQuery()
                .orderByDesc(InternshipApplication::getCreatedAt)
                .orderByDesc(InternshipApplication::getId);

        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(InternshipApplication::getStatus, parseStatus(query.getStatus()));
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(inner -> inner.like(InternshipApplication::getCompanyName, keyword)
                    .or().like(InternshipApplication::getPositionName, keyword));
        }
        applyScope(wrapper, principal, onlyMine);
        applyActionableNodeFilter(wrapper, principal, query);

        IPage<InternshipApplication> page = applicationMapper.selectPage(
                new Page<>(pageNo, pageSize), wrapper);
        List<InternshipApplication> records = page.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(List.of(), page.getTotal(), page.getCurrent(), page.getSize());
        }

        Map<Long, WorkflowInstance> instanceMap = loadInstanceMap(
                records.stream().map(InternshipApplication::getId).toList());
        Map<String, String> nodeNames = loadNodeNameMap();

        Set<Long> studentIds = records.stream().map(InternshipApplication::getStudentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = loadUserMap(studentIds);
        Map<Long, StudentProfile> profileMap = loadProfileMap(studentIds);
        Map<Long, OrgInfoMapper.OrgInfoRow> orgMap = new LinkedHashMap<>();

        List<InternshipListItemView> views = new ArrayList<>();
        for (InternshipApplication application : records) {
            SysUser student = userMap.get(application.getStudentId());
            StudentProfile profile = profileMap.get(application.getStudentId());
            String className = null;
            if (profile != null && profile.getClassId() != null) {
                OrgInfoMapper.OrgInfoRow org = orgMap.computeIfAbsent(profile.getClassId(),
                        classId -> orgInfoMapper.selectOrgInfo(classId));
                className = org == null ? null : org.getClassName();
            }
            WorkflowInstance instance = instanceMap.get(application.getId());
            String currentNodeName = instance == null ? null : nodeNames.get(instance.getCurrentNodeCode());
            views.add(new InternshipListItemView(
                    application.getId(),
                    application.getStudentId(),
                    student == null ? null : student.getRealName(),
                    profile == null ? null : profile.getStudentNo(),
                    className,
                    application.getCompanyName(),
                    application.getPositionName(),
                    application.getStartDate(),
                    application.getEndDate(),
                    application.getStatus() == null ? null : application.getStatus().name(),
                    currentNodeName,
                    application.getCreatedAt(),
                    application.getCompanyId(),
                    application.getJobId()));
        }
        return new PageResult<>(views, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional
    public InternshipActionResultView createApplication(InternshipApplyRequest request, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        validatePeriod(request.startDate(), request.endDate());

        Long active = applicationMapper.selectCount(Wrappers.<InternshipApplication>lambdaQuery()
                .eq(InternshipApplication::getStudentId, principal.userId())
                .in(InternshipApplication::getStatus,
                        InternshipStatus.IN_REVIEW, InternshipStatus.RETURNED, InternshipStatus.PASSED));
        if (active != null && active > 0) {
            throw new BizException(ResultCode.CONFLICT, "已有进行中的实习申请，请先完成或撤回");
        }

        ResolvedInternship resolved = resolveCompanyAndJob(request);
        InternshipApplication application = new InternshipApplication();
        application.setStudentId(principal.userId());
        applyRequest(application, request, resolved);
        application.setStatus(InternshipStatus.IN_REVIEW);
        application.setCounselorId(resolveCounselorId(principal.userId()));
        applicationMapper.insert(application);

        WorkflowInstance instance = startWorkflow(application, principal.userId());
        record(instance.getId(), instance.getCurrentNodeCode(), principal.userId(),
                ApprovalAction.SUBMIT, null);
        return toActionResult(application, instance);
    }

    @Override
    @Transactional(readOnly = true)
    public InternshipDetailView getDetail(Long id, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireView(application, principal);
        WorkflowInstance instance = loadInstance(application.getId());
        return buildDetail(application, instance, principal);
    }

    @Override
    @Transactional
    public InternshipActionResultView updateApplication(Long id, InternshipApplyRequest request,
                                                        JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireOwner(application, principal);
        if (application.getStatus() != InternshipStatus.RETURNED
                && application.getStatus() != InternshipStatus.PENDING) {
            throw new BizException(ResultCode.CONFLICT, "当前状态不允许修改申请");
        }
        validatePeriod(request.startDate(), request.endDate());
        ResolvedInternship resolved = resolveCompanyAndJob(request);
        applyRequest(application, request, resolved);
        application.setCounselorId(resolveCounselorId(application.getStudentId()));
        applicationMapper.updateById(application);
        return toActionResult(application, loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipActionResultView resubmit(Long id, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireOwner(application, principal);
        if (application.getStatus() != InternshipStatus.RETURNED) {
            throw new BizException(ResultCode.CONFLICT, "只有被退回的申请可以重新提交");
        }
        WorkflowInstance instance = loadInstance(application.getId());
        if (instance == null) {
            throw new BizException(ResultCode.CONFLICT, "审批流程不存在，请联系管理员");
        }
        int rows = instanceMapper.update(null, Wrappers.<WorkflowInstance>lambdaUpdate()
                .eq(WorkflowInstance::getId, instance.getId())
                .eq(WorkflowInstance::getStatus, WorkflowStatus.RETURNED)
                .set(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                .set(WorkflowInstance::getCurrentAssigneeId,
                        resolveAssignee(instance.getCurrentNodeCode(), application)));
        if (rows == 0) {
            throw new BizException(ResultCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
        updateStatus(application, InternshipStatus.IN_REVIEW, InternshipStatus.RETURNED);
        record(instance.getId(), instance.getCurrentNodeCode(), principal.userId(),
                ApprovalAction.RESUBMIT, null);
        return toActionResult(reload(application.getId()), loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipActionResultView approve(Long id, ApprovalRequest request, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        WorkflowInstance instance = requireActionable(application, principal);
        WorkflowNode node = requireNode(instance.getCurrentNodeCode());
        String nextCode = node.getNextNodeCode();

        if (!StringUtils.hasText(nextCode) || NODE_END.equals(nextCode)) {
            int instanceRows = instanceMapper.update(null, Wrappers.<WorkflowInstance>lambdaUpdate()
                    .eq(WorkflowInstance::getId, instance.getId())
                    .eq(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                    .eq(WorkflowInstance::getCurrentNodeCode, node.getNodeCode())
                    .set(WorkflowInstance::getCurrentNodeCode, NODE_END)
                    .set(WorkflowInstance::getStatus, WorkflowStatus.PASSED)
                    .set(WorkflowInstance::getFinishedAt, LocalDateTime.now())
                    .set(WorkflowInstance::getCurrentAssigneeId, null));
            if (instanceRows == 0) {
                throw new BizException(ResultCode.CONFLICT, "审批状态已变化，请刷新后重试");
            }
            updateStatus(application, InternshipStatus.PASSED, InternshipStatus.IN_REVIEW);
        } else {
            int instanceRows = instanceMapper.update(null, Wrappers.<WorkflowInstance>lambdaUpdate()
                    .eq(WorkflowInstance::getId, instance.getId())
                    .eq(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                    .eq(WorkflowInstance::getCurrentNodeCode, node.getNodeCode())
                    .set(WorkflowInstance::getCurrentNodeCode, nextCode)
                    .set(WorkflowInstance::getCurrentAssigneeId, resolveAssignee(nextCode, application)));
            if (instanceRows == 0) {
                throw new BizException(ResultCode.CONFLICT, "审批状态已变化，请刷新后重试");
            }
        }
        if (NODE_COMPANY.equals(node.getNodeCode()) && application.getMentorId() == null) {
            application.setMentorId(principal.userId());
            if (!StringUtils.hasText(application.getMentorName())) {
                SysUser mentor = sysUserMapper.selectById(principal.userId());
                if (mentor != null && StringUtils.hasText(mentor.getRealName())) {
                    application.setMentorName(mentor.getRealName());
                }
            }
            applicationMapper.updateById(application);
        }
        record(instance.getId(), node.getNodeCode(), principal.userId(), ApprovalAction.APPROVE,
                textOrNull(request == null ? null : request.comment()));
        boolean finalApproval = !StringUtils.hasText(nextCode) || NODE_END.equals(nextCode);
        notificationService.create(application.getStudentId(), "INTERNSHIP_APPROVAL",
                finalApproval ? "实习审批已通过" : "实习审批进度更新",
                finalApproval ? "你的实习申请已完成全部审批。" : "当前审批节点已通过，流程进入下一节点。",
                "INTERNSHIP", application.getId());
        return toActionResult(reload(application.getId()), loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipActionResultView returnBack(Long id, ApprovalRequest request, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        WorkflowInstance instance = requireActionable(application, principal);
        String comment = textOrNull(request == null ? null : request.comment());
        if (comment == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "退回必须填写审批意见");
        }
        WorkflowNode node = requireNode(instance.getCurrentNodeCode());
        int instanceRows = instanceMapper.update(null, Wrappers.<WorkflowInstance>lambdaUpdate()
                .eq(WorkflowInstance::getId, instance.getId())
                .eq(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                .eq(WorkflowInstance::getCurrentNodeCode, node.getNodeCode())
                .set(WorkflowInstance::getStatus, WorkflowStatus.RETURNED));
        if (instanceRows == 0) {
            throw new BizException(ResultCode.CONFLICT, "审批状态已变化，请刷新后重试");
        }
        updateStatus(application, InternshipStatus.RETURNED, InternshipStatus.IN_REVIEW);
        record(instance.getId(), node.getNodeCode(), principal.userId(), ApprovalAction.RETURN, comment);
        notificationService.create(application.getStudentId(), "INTERNSHIP_RETURNED",
                "实习申请已退回", "审批意见：" + comment, "INTERNSHIP", application.getId());
        return toActionResult(reload(application.getId()), loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipActionResultView reject(Long id, ApprovalRequest request, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        WorkflowInstance instance = requireActionable(application, principal);
        String comment = textOrNull(request == null ? null : request.comment());
        if (comment == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "驳回必须填写审批意见");
        }
        WorkflowNode node = requireNode(instance.getCurrentNodeCode());
        int instanceRows = instanceMapper.update(null, Wrappers.<WorkflowInstance>lambdaUpdate()
                .eq(WorkflowInstance::getId, instance.getId())
                .eq(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                .eq(WorkflowInstance::getCurrentNodeCode, node.getNodeCode())
                .set(WorkflowInstance::getStatus, WorkflowStatus.REJECTED)
                .set(WorkflowInstance::getFinishedAt, LocalDateTime.now())
                .set(WorkflowInstance::getCurrentAssigneeId, null));
        if (instanceRows == 0) {
            throw new BizException(ResultCode.CONFLICT, "审批状态已变化，请刷新后重试");
        }
        updateStatus(application, InternshipStatus.REJECTED, InternshipStatus.IN_REVIEW);
        record(instance.getId(), node.getNodeCode(), principal.userId(), ApprovalAction.REJECT, comment);
        notificationService.create(application.getStudentId(), "INTERNSHIP_REJECTED",
                "实习申请已驳回", "审批意见：" + comment, "INTERNSHIP", application.getId());
        return toActionResult(reload(application.getId()), loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipActionResultView complete(Long id, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireView(application, principal);
        if (application.getStatus() != InternshipStatus.PASSED) {
            throw new BizException(ResultCode.CONFLICT, "只有审批通过的实习可以结束");
        }
        boolean owner = principal.userId().equals(application.getStudentId());
        boolean counselor = hasRole(principal, RoleCode.COUNSELOR)
                && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId());
        boolean collegeAdmin = hasRole(principal, RoleCode.COLLEGE_ADMIN)
                && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId());
        if (!owner && !counselor && !collegeAdmin) {
            throw new BizException(ResultCode.FORBIDDEN, "无权结束该实习");
        }
        updateStatus(application, InternshipStatus.COMPLETED, InternshipStatus.PASSED);
        notificationService.create(application.getStudentId(), "INTERNSHIP_COMPLETED",
                "实习已结束", "你的实习流程已办结，可查看三方评价。",
                "INTERNSHIP", application.getId());
        return toActionResult(reload(application.getId()), loadInstance(application.getId()));
    }

    @Override
    @Transactional
    public InternshipLogView addLog(Long id, InternshipLogRequest request, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireOwner(application, principal);
        if (application.getStatus() != InternshipStatus.PASSED
                && application.getStatus() != InternshipStatus.COMPLETED) {
            throw new BizException(ResultCode.CONFLICT, "审批通过后才能提交实习日志");
        }
        LocalDate logDate = request.logDate();
        if (logDate.isAfter(LocalDate.now())) {
            throw new BizException(ResultCode.PARAM_INVALID, "日志日期不能晚于今天");
        }
        if (application.getStartDate() != null && logDate.isBefore(application.getStartDate())) {
            throw new BizException(ResultCode.PARAM_INVALID, "日志日期不能早于实习开始日期");
        }
        if (application.getEndDate() != null && logDate.isAfter(application.getEndDate())) {
            throw new BizException(ResultCode.PARAM_INVALID, "日志日期不能晚于实习结束日期");
        }
        Long exists = logMapper.selectCount(Wrappers.<InternshipLog>lambdaQuery()
                .eq(InternshipLog::getInternshipId, application.getId())
                .eq(InternshipLog::getLogDate, logDate));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.CONFLICT, "当天日志已提交，可直接修改或等待批阅");
        }

        InternshipLog log = new InternshipLog();
        log.setInternshipId(application.getId());
        log.setStudentId(application.getStudentId());
        log.setLogDate(logDate);
        log.setContent(request.content().trim());
        logMapper.insert(log);
        return toLogView(log, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<InternshipLogView> pageLogs(Long id, long page, long size, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireView(application, principal);
        long pageNo = Math.max(page, 1);
        long pageSize = Math.min(Math.max(size, 1), 200);

        IPage<InternshipLog> logPage = logMapper.selectPage(new Page<>(pageNo, pageSize),
                Wrappers.<InternshipLog>lambdaQuery()
                        .eq(InternshipLog::getInternshipId, application.getId())
                        .orderByDesc(InternshipLog::getLogDate)
                        .orderByDesc(InternshipLog::getId));
        List<InternshipLog> records = logPage.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(List.of(), logPage.getTotal(), logPage.getCurrent(), logPage.getSize());
        }
        Set<Long> userIds = new HashSet<>();
        records.forEach(log -> {
            if (log.getStudentId() != null) {
                userIds.add(log.getStudentId());
            }
            if (log.getReviewerId() != null) {
                userIds.add(log.getReviewerId());
            }
        });
        Map<Long, SysUser> userMap = loadUserMap(userIds);
        List<InternshipLogView> views = records.stream()
                .map(log -> toLogView(log,
                        nameOf(userMap, log.getStudentId()),
                        nameOf(userMap, log.getReviewerId())))
                .toList();
        return new PageResult<>(views, logPage.getTotal(), logPage.getCurrent(), logPage.getSize());
    }

    @Override
    @Transactional
    public InternshipLogView reviewLog(Long logId, LogReviewRequest request, JwtPrincipal principal) {
        InternshipLog log = logMapper.selectById(logId);
        if (log == null) {
            throw new BizException(ResultCode.NOT_FOUND, "实习日志不存在");
        }
        InternshipApplication application = loadApplication(log.getInternshipId());
        boolean mentor = hrCanAccess(application, principal);
        boolean counselor = hasRole(principal, RoleCode.COUNSELOR)
                && (application.getCounselorId() != null
                && application.getCounselorId().equals(principal.userId())
                || dataScopeService.canAccessStudent(principal.userId(), application.getStudentId()));
        boolean collegeAdmin = hasRole(principal, RoleCode.COLLEGE_ADMIN)
                && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId());
        if (!mentor && !counselor && !collegeAdmin) {
            throw new BizException(ResultCode.FORBIDDEN, "无权批阅该日志");
        }
        log.setReviewComment(request.reviewComment().trim());
        log.setReviewerId(principal.userId());
        log.setReviewedAt(LocalDateTime.now());
        logMapper.updateById(log);

        Map<Long, SysUser> userMap = loadUserMap(Set.of(principal.userId(), application.getStudentId()));
        return toLogView(log, nameOf(userMap, application.getStudentId()), nameOf(userMap, principal.userId()));
    }

    @Override
    @Transactional
    public EvaluationSummaryView submitEvaluation(Long id, EvaluationRequest request, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireView(application, principal);
        if (application.getStatus() != InternshipStatus.PASSED
                && application.getStatus() != InternshipStatus.COMPLETED) {
            throw new BizException(ResultCode.CONFLICT, "审批通过后才能提交评价");
        }
        EvaluationType type = resolveEvaluationType(application, principal);
        Long exists = evaluationMapper.selectCount(Wrappers.<InternshipEvaluation>lambdaQuery()
                .eq(InternshipEvaluation::getInternshipId, application.getId())
                .eq(InternshipEvaluation::getEvaluatorType, type)
                .eq(InternshipEvaluation::getEvaluatorId, principal.userId()));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.CONFLICT, "你已提交过评价，如需修改请联系管理员");
        }
        InternshipEvaluation evaluation = new InternshipEvaluation();
        evaluation.setInternshipId(application.getId());
        evaluation.setEvaluatorId(principal.userId());
        evaluation.setEvaluatorType(type);
        evaluation.setScore(request.score());
        evaluation.setComment(textOrNull(request.comment()));
        evaluationMapper.insert(evaluation);
        return buildSummary(application.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationSummaryView getSummary(Long id, JwtPrincipal principal) {
        InternshipApplication application = loadApplication(id);
        requireView(application, principal);
        return buildSummary(application.getId());
    }

    // ---------------------------------------------------------------- 流程与视图

    private WorkflowInstance startWorkflow(InternshipApplication application, Long submitterId) {
        WorkflowDefinition definition = definitionMapper.selectOne(
                Wrappers.<WorkflowDefinition>lambdaQuery()
                        .eq(WorkflowDefinition::getProcessCode, PROCESS_CODE)
                        .eq(WorkflowDefinition::getStatus, 1)
                        .last("LIMIT 1"));
        if (definition == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "实习审批流程未初始化，请先执行 10-internship.sql");
        }
        WorkflowNode first = nodeMapper.selectOne(Wrappers.<WorkflowNode>lambdaQuery()
                .eq(WorkflowNode::getDefinitionId, definition.getId())
                .ne(WorkflowNode::getNodeCode, NODE_END)
                .eq(WorkflowNode::getStatus, 1)
                .orderByAsc(WorkflowNode::getNodeOrder)
                .last("LIMIT 1"));
        if (first == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "实习审批流程缺少审批节点");
        }
        WorkflowInstance instance = new WorkflowInstance();
        instance.setDefinitionId(definition.getId());
        instance.setBusinessType(BUSINESS_TYPE);
        instance.setBusinessId(application.getId());
        instance.setCurrentNodeCode(first.getNodeCode());
        instance.setCurrentAssigneeId(resolveAssignee(first.getNodeCode(), application));
        instance.setStatus(WorkflowStatus.RUNNING);
        instance.setStartedAt(LocalDateTime.now());
        instanceMapper.insert(instance);
        return instance;
    }

    private InternshipDetailView buildDetail(InternshipApplication application, WorkflowInstance instance,
                                             JwtPrincipal principal) {
        SysUser student = sysUserMapper.selectById(application.getStudentId());
        StudentProfile profile = studentProfileMapper.selectByUserId(application.getStudentId());
        Long classId = profile == null ? null : profile.getClassId();
        OrgInfoMapper.OrgInfoRow org = classId == null ? null : orgInfoMapper.selectOrgInfo(classId);

        SysUser mentor = application.getMentorId() == null ? null
                : sysUserMapper.selectById(application.getMentorId());
        SysUser counselor = application.getCounselorId() == null ? null
                : sysUserMapper.selectById(application.getCounselorId());

        WorkflowNode currentNode = instance == null ? null : findNode(instance.getCurrentNodeCode());
        WorkflowNodeView currentNodeView = currentNode == null ? null : new WorkflowNodeView(
                currentNode.getNodeCode(), currentNode.getNodeName(), currentNode.getApproverRole());

        List<ApprovalRecordView> timeline = buildTimeline(instance);
        long logCount = logMapper.selectCount(Wrappers.<InternshipLog>lambdaQuery()
                .eq(InternshipLog::getInternshipId, application.getId()));
        EvaluationSummaryView evaluation = buildSummary(application.getId());
        InternshipActionsView actions = buildActions(application, instance, principal, evaluation);

        return new InternshipDetailView(
                application.getId(),
                application.getStudentId(),
                student == null ? null : student.getRealName(),
                profile == null ? null : profile.getStudentNo(),
                org == null ? null : org.getCollegeName(),
                org == null ? null : org.getClassName(),
                application.getCompanyName(),
                application.getPositionName(),
                application.getMentorName() != null ? application.getMentorName()
                        : (mentor == null ? null : mentor.getRealName()),
                counselor == null ? null : counselor.getRealName(),
                application.getStartDate(),
                application.getEndDate(),
                application.getDescription(),
                application.getStatus() == null ? null : application.getStatus().name(),
                instance == null || instance.getStatus() == null ? null : instance.getStatus().name(),
                currentNodeView,
                timeline,
                actions,
                logCount,
                evaluation,
                application.getCompanyId(),
                application.getJobId());
    }

    private List<ApprovalRecordView> buildTimeline(WorkflowInstance instance) {
        if (instance == null) {
            return List.of();
        }
        List<WorkflowApprovalRecord> records = approvalRecordMapper.selectList(
                Wrappers.<WorkflowApprovalRecord>lambdaQuery()
                        .eq(WorkflowApprovalRecord::getInstanceId, instance.getId())
                        .orderByAsc(WorkflowApprovalRecord::getCreatedAt)
                        .orderByAsc(WorkflowApprovalRecord::getId));
        if (records.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = records.stream().map(WorkflowApprovalRecord::getApproverId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = loadUserMap(userIds);
        Map<String, String> nodeNames = loadNodeNameMap();
        return records.stream()
                .map(record -> new ApprovalRecordView(
                        record.getNodeCode(),
                        nodeNames.get(record.getNodeCode()),
                        nameOf(userMap, record.getApproverId()),
                        record.getAction() == null ? null : record.getAction().name(),
                        record.getComment(),
                        record.getCreatedAt()))
                .toList();
    }

    private InternshipActionsView buildActions(InternshipApplication application, WorkflowInstance instance,
                                               JwtPrincipal principal, EvaluationSummaryView evaluation) {
        boolean running = instance != null && instance.getStatus() == WorkflowStatus.RUNNING;
        boolean actionable = running && canAct(application, instance.getCurrentNodeCode(), principal);
        boolean owner = principal.userId().equals(application.getStudentId());
        boolean returned = application.getStatus() == InternshipStatus.RETURNED;
        boolean passedOrCompleted = application.getStatus() == InternshipStatus.PASSED
                || application.getStatus() == InternshipStatus.COMPLETED;
        boolean evaluated = evaluation != null && evaluation.evaluatedCount() > 0
                && hasEvaluated(application.getId(), principal.userId());
        boolean canComplete = application.getStatus() == InternshipStatus.PASSED
                && (owner || hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN));
        return new InternshipActionsView(
                actionable,
                actionable,
                actionable,
                owner && (returned || application.getStatus() == InternshipStatus.PENDING),
                owner && returned,
                owner && passedOrCompleted,
                passedOrCompleted && !evaluated,
                canComplete);
    }

    private InternshipActionResultView toActionResult(InternshipApplication application, WorkflowInstance instance) {
        WorkflowNode node = instance == null ? null : findNode(instance.getCurrentNodeCode());
        return new InternshipActionResultView(
                application.getId(),
                application.getStatus() == null ? null : application.getStatus().name(),
                instance == null ? null : instance.getCurrentNodeCode(),
                node == null ? null : node.getNodeName(),
                instance == null || instance.getStatus() == null ? null : instance.getStatus().name());
    }

    private InternshipLogView toLogView(InternshipLog log, String studentName, String reviewerName) {
        return new InternshipLogView(
                log.getId(),
                log.getInternshipId(),
                studentName,
                log.getLogDate(),
                log.getContent(),
                log.getReviewComment(),
                reviewerName,
                log.getReviewedAt(),
                log.getCreatedAt());
    }

    private EvaluationSummaryView buildSummary(Long internshipId) {
        List<InternshipEvaluation> evaluations = evaluationMapper.selectList(
                Wrappers.<InternshipEvaluation>lambdaQuery()
                        .eq(InternshipEvaluation::getInternshipId, internshipId)
                        .orderByDesc(InternshipEvaluation::getCreatedAt));
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        weights.put("company", weightCompany);
        weights.put("school", weightSchool);
        weights.put("student", weightStudent);
        if (evaluations.isEmpty()) {
            return new EvaluationSummaryView(List.of(), weights, null, false, 0);
        }
        Set<Long> userIds = evaluations.stream().map(InternshipEvaluation::getEvaluatorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = loadUserMap(userIds);

        Map<EvaluationType, BigDecimal> scoreByType = new LinkedHashMap<>();
        List<EvaluationItemView> items = new ArrayList<>();
        for (InternshipEvaluation evaluation : evaluations) {
            items.add(new EvaluationItemView(
                    evaluation.getEvaluatorType() == null ? null : evaluation.getEvaluatorType().name(),
                    nameOf(userMap, evaluation.getEvaluatorId()),
                    evaluation.getScore(),
                    evaluation.getComment(),
                    evaluation.getCreatedAt()));
            if (evaluation.getEvaluatorType() != null && evaluation.getScore() != null) {
                scoreByType.putIfAbsent(evaluation.getEvaluatorType(), evaluation.getScore());
            }
        }
        boolean completed = scoreByType.containsKey(EvaluationType.COMPANY)
                && scoreByType.containsKey(EvaluationType.SCHOOL)
                && scoreByType.containsKey(EvaluationType.STUDENT);
        BigDecimal weighted = null;
        if (completed) {
            weighted = scoreByType.get(EvaluationType.COMPANY).multiply(weightCompany)
                    .add(scoreByType.get(EvaluationType.SCHOOL).multiply(weightSchool))
                    .add(scoreByType.get(EvaluationType.STUDENT).multiply(weightStudent))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return new EvaluationSummaryView(items, weights, weighted, completed, scoreByType.size());
    }

    private boolean hasEvaluated(Long internshipId, Long evaluatorId) {
        Long count = evaluationMapper.selectCount(Wrappers.<InternshipEvaluation>lambdaQuery()
                .eq(InternshipEvaluation::getInternshipId, internshipId)
                .eq(InternshipEvaluation::getEvaluatorId, evaluatorId));
        return count != null && count > 0;
    }

    // ---------------------------------------------------------------- 权限

    private void applyScope(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InternshipApplication> wrapper,
                            JwtPrincipal principal, boolean onlyMine) {
        boolean student = hasRole(principal, RoleCode.STUDENT);
        boolean hr = hasRole(principal, RoleCode.HR);
        boolean counselor = hasRole(principal, RoleCode.COUNSELOR);
        boolean collegeAdmin = hasRole(principal, RoleCode.COLLEGE_ADMIN);

        if (student && !hr && !counselor && !collegeAdmin) {
            wrapper.eq(InternshipApplication::getStudentId, principal.userId());
            return;
        }
        if (onlyMine) {
            if (hr) {
                applyHrScope(wrapper, principal);
            } else if (counselor) {
                Set<Long> scope = dataScopeService.getAccessibleUserIds(principal.userId());
                wrapper.and(inner -> inner
                        .eq(InternshipApplication::getCounselorId, principal.userId())
                        .or().in(!scope.isEmpty(), InternshipApplication::getStudentId, scope));
            } else if (collegeAdmin) {
                Set<Long> scope = dataScopeService.getAccessibleUserIds(principal.userId());
                wrapper.in(InternshipApplication::getStudentId, scope.isEmpty() ? Set.of(-1L) : scope);
            }
            if (student) {
                wrapper.eq(InternshipApplication::getStudentId, principal.userId());
            }
            return;
        }
        if (hr && !counselor && !collegeAdmin) {
            applyHrScope(wrapper, principal);
            return;
        }
        if (counselor || collegeAdmin) {
            Set<Long> scope = dataScopeService.getAccessibleUserIds(principal.userId());
            if (counselor && !collegeAdmin) {
                wrapper.and(inner -> inner.eq(InternshipApplication::getCounselorId, principal.userId())
                        .or().in(!scope.isEmpty(), InternshipApplication::getStudentId, scope));
            } else {
                wrapper.in(InternshipApplication::getStudentId,
                        scope.isEmpty() ? Set.of(-1L) : scope);
            }
            return;
        }
        wrapper.eq(InternshipApplication::getStudentId, principal.userId());
    }

    /**
     * 审批待办列表只展示「当前节点属于本人角色」的记录，避免辅导员看到企业节点等无法操作的记录。
     * 仅在显式查询「审批中」（status=IN_REVIEW）时生效；日志下拉、全部状态等不带该条件的查询不做节点限制，
     * 否则已结束（COMPLETED）等历史申请会被错误过滤，导致辅导员/导师无法查看和批阅历史日志。
     */
    private void applyActionableNodeFilter(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InternshipApplication> wrapper,
                                           JwtPrincipal principal, InternshipQuery query) {
        if (hasRole(principal, RoleCode.STUDENT)) {
            return;
        }
        boolean hr = hasRole(principal, RoleCode.HR);
        boolean counselor = hasRole(principal, RoleCode.COUNSELOR);
        boolean collegeAdmin = hasRole(principal, RoleCode.COLLEGE_ADMIN);
        if (!hr && !counselor && !collegeAdmin) {
            return;
        }
        if (!StringUtils.hasText(query.getStatus())
                || parseStatus(query.getStatus()) != InternshipStatus.IN_REVIEW) {
            return;
        }
        List<String> nodeCodes = new ArrayList<>();
        if (hr) {
            nodeCodes.add(NODE_COMPANY);
        }
        if (counselor) {
            nodeCodes.add(NODE_COUNSELOR);
        }
        if (collegeAdmin) {
            nodeCodes.add(NODE_COLLEGE);
        }
        List<Long> businessIds = instanceMapper.selectList(Wrappers.<WorkflowInstance>lambdaQuery()
                        .eq(WorkflowInstance::getStatus, WorkflowStatus.RUNNING)
                        .in(WorkflowInstance::getCurrentNodeCode, nodeCodes))
                .stream()
                .map(WorkflowInstance::getBusinessId)
                .filter(Objects::nonNull)
                .toList();
        wrapper.in(InternshipApplication::getId, businessIds.isEmpty() ? List.of(-1L) : businessIds);
    }

    private void requireView(InternshipApplication application, JwtPrincipal principal) {
        if (principal == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        if (principal.userId().equals(application.getStudentId())) {
            return;
        }
        if (hrCanAccess(application, principal)) {
            return;
        }
        if (hasRole(principal, RoleCode.COUNSELOR)
                && application.getCounselorId() != null
                && application.getCounselorId().equals(principal.userId())) {
            return;
        }
        if (hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN)
                && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId())) {
            return;
        }
        throw new BizException(ResultCode.FORBIDDEN, "无权查看该实习申请");
    }

    private void requireOwner(InternshipApplication application, JwtPrincipal principal) {
        if (!principal.userId().equals(application.getStudentId())) {
            throw new BizException(ResultCode.FORBIDDEN, "只有申请学生本人可以操作");
        }
    }

    private WorkflowInstance requireActionable(InternshipApplication application, JwtPrincipal principal) {
        if (application.getStatus() != InternshipStatus.IN_REVIEW) {
            throw new BizException(ResultCode.CONFLICT, "当前状态不允许审批");
        }
        WorkflowInstance instance = loadInstance(application.getId());
        if (instance == null || instance.getStatus() != WorkflowStatus.RUNNING) {
            throw new BizException(ResultCode.CONFLICT, "审批流程已结束或已退回");
        }
        if (!canAct(application, instance.getCurrentNodeCode(), principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "当前节点不由你审批");
        }
        return instance;
    }

    private boolean canAct(InternshipApplication application, String nodeCode, JwtPrincipal principal) {
        if (!StringUtils.hasText(nodeCode) || principal == null) {
            return false;
        }
        switch (nodeCode) {
            case NODE_COMPANY -> {
                return hrCanAccess(application, principal);
            }
            case NODE_COUNSELOR -> {
                return hasRole(principal, RoleCode.COUNSELOR)
                        && ((application.getCounselorId() != null
                        && application.getCounselorId().equals(principal.userId()))
                        || dataScopeService.canAccessStudent(principal.userId(), application.getStudentId()));
            }
            case NODE_COLLEGE -> {
                return hasRole(principal, RoleCode.COLLEGE_ADMIN)
                        && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId());
            }
            default -> {
                return false;
            }
        }
    }

    private EvaluationType resolveEvaluationType(InternshipApplication application, JwtPrincipal principal) {
        if (principal.userId().equals(application.getStudentId())) {
            return EvaluationType.STUDENT;
        }
        if (hrCanAccess(application, principal)) {
            return EvaluationType.COMPANY;
        }
        if (hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN)
                && dataScopeService.canAccessStudent(principal.userId(), application.getStudentId())) {
            return EvaluationType.SCHOOL;
        }
        if (hasRole(principal, RoleCode.COUNSELOR)
                && application.getCounselorId() != null
                && application.getCounselorId().equals(principal.userId())) {
            return EvaluationType.SCHOOL;
        }
        throw new BizException(ResultCode.FORBIDDEN, "无权提交该实习评价");
    }

    // ---------------------------------------------------------------- 工具

    private void applyRequest(InternshipApplication application, InternshipApplyRequest request,
                              ResolvedInternship resolved) {
        application.setCompanyId(resolved.companyId());
        application.setCompanyName(resolved.companyName());
        application.setJobId(resolved.jobId());
        application.setPositionName(resolved.positionName());
        application.setMentorName(textOrNull(request.mentorName()));
        application.setMentorId(null);
        application.setStartDate(request.startDate());
        application.setEndDate(request.endDate());
        application.setDescription(textOrNull(request.description()));
    }

    private ResolvedInternship resolveCompanyAndJob(InternshipApplyRequest request) {
        Long companyId = request.companyId();
        String positionName = textOrNull(request.positionName());

        if (request.jobId() != null) {
            JobPost job = jobPostMapper.selectById(request.jobId());
            if (job == null || job.getStatus() != JobStatus.PUBLISHED) {
                throw new BizException(ResultCode.PARAM_INVALID, "关联岗位不存在或已下架");
            }
            if (companyId == null) {
                companyId = job.getCompanyId();
            } else if (!companyId.equals(job.getCompanyId())) {
                throw new BizException(ResultCode.PARAM_INVALID, "关联岗位与所选企业不一致");
            }
            if (!StringUtils.hasText(positionName)) {
                positionName = job.getJobName();
            }
        }

        if (companyId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "请选择实习企业");
        }
        CompanyRef company = companyRefMapper.selectById(companyId);
        if (company == null || !Integer.valueOf(1).equals(company.getStatus())) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习企业不存在或已停用");
        }
        if (!StringUtils.hasText(positionName)) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习岗位不能为空");
        }

        return new ResolvedInternship(company.getId(), company.getCompanyName(),
                request.jobId(), positionName.trim());
    }

    private List<Long> hrCompanyIds(JwtPrincipal principal) {
        if (!hasRole(principal, RoleCode.HR)) {
            return List.of();
        }
        List<Long> companyIds = companyUserMapper.selectCompanyIdsByUserId(principal.userId());
        return companyIds == null ? List.of() : companyIds;
    }

    private boolean hrCanAccess(InternshipApplication application, JwtPrincipal principal) {
        if (!hasRole(principal, RoleCode.HR)) {
            return false;
        }
        if (application.getCompanyId() != null) {
            boolean sameCompany = hrCompanyIds(principal).contains(application.getCompanyId());
            if (!sameCompany) {
                return false;
            }
            return application.getMentorId() == null
                    || application.getMentorId().equals(principal.userId());
        }
        return application.getMentorId() != null
                && application.getMentorId().equals(principal.userId());
    }

    private void applyHrScope(
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InternshipApplication> wrapper,
            JwtPrincipal principal) {
        List<Long> companyIds = hrCompanyIds(principal);
        List<Long> safeCompanyIds = companyIds.isEmpty() ? List.of(-1L) : companyIds;
        wrapper.and(scope -> scope
                .and(sameCompany -> sameCompany
                        .in(InternshipApplication::getCompanyId, safeCompanyIds)
                        .and(mentor -> mentor.isNull(InternshipApplication::getMentorId)
                                .or().eq(InternshipApplication::getMentorId, principal.userId())))
                .or(legacy -> legacy.isNull(InternshipApplication::getCompanyId)
                        .eq(InternshipApplication::getMentorId, principal.userId())));
    }

    private record ResolvedInternship(Long companyId, String companyName, Long jobId,
                                      String positionName) {
    }

    private void validatePeriod(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习起止日期不能为空");
        }
        if (startDate.isAfter(endDate)) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习开始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_DAYS) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习时长不能超过 365 天");
        }
    }

    private InternshipApplication loadApplication(Long id) {
        InternshipApplication application = applicationMapper.selectById(id);
        if (application == null) {
            throw new BizException(ResultCode.NOT_FOUND, "实习申请不存在");
        }
        return application;
    }

    private InternshipApplication reload(Long id) {
        return loadApplication(id);
    }

    private WorkflowInstance loadInstance(Long applicationId) {
        return instanceMapper.selectOne(Wrappers.<WorkflowInstance>lambdaQuery()
                .eq(WorkflowInstance::getBusinessType, BUSINESS_TYPE)
                .eq(WorkflowInstance::getBusinessId, applicationId)
                .orderByDesc(WorkflowInstance::getId)
                .last("LIMIT 1"));
    }

    private Map<Long, WorkflowInstance> loadInstanceMap(List<Long> applicationIds) {
        if (applicationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<WorkflowInstance> instances = instanceMapper.selectList(
                Wrappers.<WorkflowInstance>lambdaQuery()
                        .eq(WorkflowInstance::getBusinessType, BUSINESS_TYPE)
                        .in(WorkflowInstance::getBusinessId, applicationIds));
        Map<Long, WorkflowInstance> map = new LinkedHashMap<>();
        for (WorkflowInstance instance : instances) {
            map.putIfAbsent(instance.getBusinessId(), instance);
        }
        return map;
    }

    private WorkflowNode findNode(String nodeCode) {
        if (!StringUtils.hasText(nodeCode)) {
            return null;
        }
        WorkflowDefinition definition = definitionMapper.selectOne(
                Wrappers.<WorkflowDefinition>lambdaQuery()
                        .eq(WorkflowDefinition::getProcessCode, PROCESS_CODE)
                        .last("LIMIT 1"));
        if (definition == null) {
            return null;
        }
        return nodeMapper.selectOne(Wrappers.<WorkflowNode>lambdaQuery()
                .eq(WorkflowNode::getDefinitionId, definition.getId())
                .eq(WorkflowNode::getNodeCode, nodeCode)
                .last("LIMIT 1"));
    }

    private WorkflowNode requireNode(String nodeCode) {
        WorkflowNode node = findNode(nodeCode);
        if (node == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "审批节点配置缺失：" + nodeCode);
        }
        return node;
    }

    private Map<String, String> loadNodeNameMap() {
        WorkflowDefinition definition = definitionMapper.selectOne(
                Wrappers.<WorkflowDefinition>lambdaQuery()
                        .eq(WorkflowDefinition::getProcessCode, PROCESS_CODE)
                        .last("LIMIT 1"));
        if (definition == null) {
            return Collections.emptyMap();
        }
        return nodeMapper.selectList(Wrappers.<WorkflowNode>lambdaQuery()
                        .eq(WorkflowNode::getDefinitionId, definition.getId()))
                .stream()
                .collect(Collectors.toMap(WorkflowNode::getNodeCode, WorkflowNode::getNodeName,
                        (first, second) -> first));
    }

    private Long resolveAssignee(String nodeCode, InternshipApplication application) {
        if (nodeCode == null) {
            return null;
        }
        return switch (nodeCode) {
            case NODE_COMPANY -> application.getMentorId();
            case NODE_COUNSELOR -> application.getCounselorId();
            default -> null;
        };
    }

    private Long resolveCounselorId(Long studentId) {
        StudentProfile profile = studentProfileMapper.selectByUserId(studentId);
        if (profile == null || profile.getClassId() == null) {
            return null;
        }
        long counselorCount = counselorClassMapper.countByClassId(profile.getClassId());
        if (counselorCount != 1L) {
            return null;
        }
        return counselorClassMapper.selectCounselorIdByClassId(profile.getClassId());
    }

    private void updateStatus(InternshipApplication application, InternshipStatus target,
                              InternshipStatus expected) {
        int rows = applicationMapper.update(null, Wrappers.<InternshipApplication>lambdaUpdate()
                .eq(InternshipApplication::getId, application.getId())
                .eq(InternshipApplication::getStatus, expected)
                .set(InternshipApplication::getStatus, target));
        if (rows == 0) {
            throw new BizException(ResultCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
        application.setStatus(target);
    }

    private void record(Long instanceId, String nodeCode, Long approverId,
                        ApprovalAction action, String comment) {
        WorkflowApprovalRecord record = new WorkflowApprovalRecord();
        record.setInstanceId(instanceId);
        record.setNodeCode(nodeCode);
        record.setApproverId(approverId);
        record.setAction(action);
        record.setComment(comment);
        record.setCreatedAt(LocalDateTime.now());
        approvalRecordMapper.insert(record);
    }

    private Map<Long, SysUser> loadUserMap(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return sysUserMapper.selectByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity(), (first, second) -> first));
    }

    private Map<Long, StudentProfile> loadProfileMap(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return studentProfileMapper.selectList(Wrappers.<StudentProfile>lambdaQuery()
                        .in(StudentProfile::getUserId, userIds))
                .stream()
                .collect(Collectors.toMap(StudentProfile::getUserId, Function.identity(),
                        (first, second) -> first));
    }

    private String nameOf(Map<Long, SysUser> userMap, Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMap.get(userId);
        return user == null ? null : user.getRealName();
    }

    private InternshipStatus parseStatus(String status) {
        try {
            return InternshipStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BizException(ResultCode.PARAM_INVALID, "实习状态取值非法：" + status);
        }
    }

    private String textOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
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
}
