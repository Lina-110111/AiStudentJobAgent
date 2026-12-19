package com.campus.jobagent.modules.internship.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.internship.dto.ApprovalRequest;
import com.campus.jobagent.modules.internship.dto.EvaluationRequest;
import com.campus.jobagent.modules.internship.dto.InternshipApplyRequest;
import com.campus.jobagent.modules.internship.dto.InternshipLogRequest;
import com.campus.jobagent.modules.internship.dto.InternshipQuery;
import com.campus.jobagent.modules.internship.entity.InternshipApplication;
import com.campus.jobagent.modules.internship.entity.InternshipEvaluation;
import com.campus.jobagent.modules.internship.entity.WorkflowDefinition;
import com.campus.jobagent.modules.internship.entity.WorkflowInstance;
import com.campus.jobagent.modules.internship.entity.WorkflowNode;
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
import com.campus.jobagent.modules.internship.vo.EvaluationSummaryView;
import com.campus.jobagent.modules.internship.vo.InternshipCompanyView;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.JobStatus;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.mapper.CompanyUserMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 实习管理核心规则单元测试：参数校验、并发/状态守卫、节点权限、三方评价加权。
 */
class InternshipServiceImplTest {

    private InternshipApplicationMapper applicationMapper;
    private WorkflowDefinitionMapper definitionMapper;
    private WorkflowInstanceMapper instanceMapper;
    private WorkflowNodeMapper nodeMapper;
    private WorkflowApprovalRecordMapper approvalRecordMapper;
    private InternshipLogMapper logMapper;
    private InternshipEvaluationMapper evaluationMapper;
    private CounselorClassMapper counselorClassMapper;
    private OrgInfoMapper orgInfoMapper;
    private StudentProfileMapper studentProfileMapper;
    private SysUserMapper sysUserMapper;
    private DataScopeService dataScopeService;
    private CompanyRefMapper companyRefMapper;
    private JobPostMapper jobPostMapper;
    private CompanyUserMapper companyUserMapper;
    private NotificationService notificationService;
    private InternshipServiceImpl service;

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(1L, "student1", "STUDENT", List.of("STUDENT"), "jti-student");
    private static final JwtPrincipal COUNSELOR =
            new JwtPrincipal(3L, "counselor1", "COUNSELOR", List.of("COUNSELOR"), "jti-counselor");

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant =
                new MapperBuilderAssistant(new MybatisConfiguration(), "");
        assistant.setCurrentNamespace("internship-test");
        TableInfoHelper.initTableInfo(assistant, InternshipApplication.class);
        TableInfoHelper.initTableInfo(assistant, WorkflowInstance.class);
    }

    @BeforeEach
    void setUp() {
        applicationMapper = Mockito.mock(InternshipApplicationMapper.class);
        definitionMapper = Mockito.mock(WorkflowDefinitionMapper.class);
        instanceMapper = Mockito.mock(WorkflowInstanceMapper.class);
        nodeMapper = Mockito.mock(WorkflowNodeMapper.class);
        approvalRecordMapper = Mockito.mock(WorkflowApprovalRecordMapper.class);
        logMapper = Mockito.mock(InternshipLogMapper.class);
        evaluationMapper = Mockito.mock(InternshipEvaluationMapper.class);
        counselorClassMapper = Mockito.mock(CounselorClassMapper.class);
        orgInfoMapper = Mockito.mock(OrgInfoMapper.class);
        studentProfileMapper = Mockito.mock(StudentProfileMapper.class);
        sysUserMapper = Mockito.mock(SysUserMapper.class);
        dataScopeService = Mockito.mock(DataScopeService.class);
        companyRefMapper = Mockito.mock(CompanyRefMapper.class);
        jobPostMapper = Mockito.mock(JobPostMapper.class);
        companyUserMapper = Mockito.mock(CompanyUserMapper.class);
        notificationService = Mockito.mock(NotificationService.class);
        service = new InternshipServiceImpl(
                applicationMapper,
                definitionMapper,
                instanceMapper,
                nodeMapper,
                approvalRecordMapper,
                logMapper,
                evaluationMapper,
                counselorClassMapper,
                orgInfoMapper,
                studentProfileMapper,
                sysUserMapper,
                dataScopeService,
                companyRefMapper,
                jobPostMapper,
                companyUserMapper,
                notificationService);
    }

    private static InternshipApplication application(InternshipStatus status) {
        InternshipApplication application = new InternshipApplication();
        application.setId(1L);
        application.setStudentId(1L);
        application.setCompanyName("成都天府软件有限公司");
        application.setPositionName("Java 后端开发实习生");
        application.setMentorId(2L);
        application.setCounselorId(3L);
        application.setStartDate(LocalDate.of(2026, 12, 1));
        application.setEndDate(LocalDate.of(2027, 3, 1));
        application.setStatus(status);
        return application;
    }

    private static WorkflowInstance instance(WorkflowStatus status, String nodeCode) {
        WorkflowInstance instance = new WorkflowInstance();
        instance.setId(10L);
        instance.setBusinessId(1L);
        instance.setCurrentNodeCode(nodeCode);
        instance.setStatus(status);
        return instance;
    }

    private static WorkflowNode node(String code, String next) {
        WorkflowNode node = new WorkflowNode();
        node.setId(100L);
        node.setNodeCode(code);
        node.setNextNodeCode(next);
        node.setStatus(1);
        return node;
    }

    @Test
    @DisplayName("开始日期晚于结束日期时拒绝创建，且不落库")
    void createRejectsReversedPeriod() {
        InternshipApplyRequest request = new InternshipApplyRequest(
                null, null, "Java 后端开发实习生", "演示企业HR",
                LocalDate.of(2027, 1, 10), LocalDate.of(2026, 12, 10), "说明");

        BizException exception = assertThrows(BizException.class,
                () -> service.createApplication(request, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verify(applicationMapper, never()).insert(any(InternshipApplication.class));
    }

    @Test
    @DisplayName("已有进行中的实习申请时拒绝新建")
    void createRejectsDuplicateActiveApplication() {
        when(applicationMapper.selectCount(any())).thenReturn(1L);
        InternshipApplyRequest request = new InternshipApplyRequest(
                null, null, "Java 后端开发实习生", "演示企业HR",
                LocalDate.of(2026, 12, 10), LocalDate.of(2027, 3, 1), "说明");

        BizException exception = assertThrows(BizException.class,
                () -> service.createApplication(request, STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
        verify(applicationMapper, never()).insert(any(InternshipApplication.class));
    }

    @Test
    @DisplayName("非当前节点审批人（辅导员的账号审企业节点）返回 403")
    void approveRejectsNonApprover() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.IN_REVIEW));
        when(instanceMapper.selectOne(any())).thenReturn(instance(WorkflowStatus.RUNNING, "COMPANY_REVIEW"));

        BizException exception = assertThrows(BizException.class,
                () -> service.approve(1L, new ApprovalRequest("越权审批"), COUNSELOR));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    @DisplayName("流程已结束时再次审批返回 409")
    void approveRejectsFinishedWorkflow() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.IN_REVIEW));
        when(instanceMapper.selectOne(any())).thenReturn(instance(WorkflowStatus.PASSED, "END"));

        JwtPrincipal hr = new JwtPrincipal(2L, "hr1", "HR", List.of("HR"), "jti-hr");
        BizException exception = assertThrows(BizException.class,
                () -> service.approve(1L, new ApprovalRequest("重复审批"), hr));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    @Test
    @DisplayName("审批通过前不能提交三方评价")
    void evaluationRejectsBeforePassed() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.IN_REVIEW));

        BizException exception = assertThrows(BizException.class,
                () -> service.submitEvaluation(1L, new EvaluationRequest(new BigDecimal("90"), "评语"), STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    @Test
    @DisplayName("只有被退回的申请可以重新提交")
    void resubmitRejectsNonReturnedApplication() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.IN_REVIEW));

        BizException exception = assertThrows(BizException.class,
                () -> service.resubmit(1L, STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    @Test
    @DisplayName("同一天重复提交实习日志返回 409")
    void addLogRejectsDuplicateDate() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.PASSED));
        when(logMapper.selectCount(any())).thenReturn(1L);

        BizException exception = assertThrows(BizException.class,
                () -> service.addLog(1L, new InternshipLogRequest(LocalDate.of(2026, 12, 5), "当天工作记录"), STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
        verify(logMapper, never()).insert(any(com.campus.jobagent.modules.internship.entity.InternshipLog.class));
    }

    @Test
    @DisplayName("三方齐全时按 50%/30%/20% 加权并保留两位小数")
    void evaluationCalculatesWeightedScore() {
        when(applicationMapper.selectById(1L)).thenReturn(application(InternshipStatus.PASSED));
        when(evaluationMapper.selectCount(any())).thenReturn(0L);
        when(evaluationMapper.insert(any(InternshipEvaluation.class))).thenReturn(1);
        when(evaluationMapper.selectList(any())).thenReturn(List.of(
                evaluation(EvaluationType.COMPANY, 2L, "90"),
                evaluation(EvaluationType.SCHOOL, 3L, "85"),
                evaluation(EvaluationType.STUDENT, 1L, "95")));
        SysUser company = user(2L, "演示企业HR");
        SysUser school = user(3L, "演示辅导员");
        SysUser student = user(1L, "演示学生");
        when(sysUserMapper.selectByIds(any())).thenReturn(List.of(company, school, student));

        EvaluationSummaryView summary = service.submitEvaluation(
                1L, new EvaluationRequest(new BigDecimal("95"), "收获很大"), STUDENT);

        assertEquals(new BigDecimal("89.50"), summary.weightedScore());
        assertTrue(summary.completed());
        assertEquals(3, summary.evaluatedCount());
        assertEquals(3, summary.evaluations().size());
    }

    @Test
    @DisplayName("辅导员日志下拉不带状态时不做审批节点过滤，已结束实习不会被隐藏")
    void counselorLogDropdownSkipsTodoNodeFilter() {
        InternshipQuery query = new InternshipQuery();
        query.setOnlyMine(true);
        when(applicationMapper.selectPage(any(), any())).thenReturn(new Page<>());

        service.pageApplications(query, COUNSELOR);

        verify(instanceMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("辅导员审批待办显式查询 IN_REVIEW 时按当前节点过滤")
    void counselorApprovalTodoAppliesNodeFilter() {
        InternshipQuery query = new InternshipQuery();
        query.setStatus("IN_REVIEW");
        query.setOnlyMine(true);
        when(applicationMapper.selectPage(any(), any())).thenReturn(new Page<>());
        when(instanceMapper.selectList(any())).thenReturn(List.of());

        service.pageApplications(query, COUNSELOR);

        verify(instanceMapper, Mockito.times(1)).selectList(any());
    }

    @Test
    @DisplayName("学生申请页可获取启用企业下拉数据")
    void listCompaniesReturnsEnabledCompanies() {
        CompanyRef company = new CompanyRef();
        company.setId(1L);
        company.setCompanyName("演示企业");
        company.setStatus(1);
        when(companyRefMapper.selectList(any())).thenReturn(List.of(company));

        List<InternshipCompanyView> result = service.listCompanies();

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).id());
        assertEquals("演示企业", result.get(0).companyName());
    }

    @Test
    @DisplayName("企业不存在或停用时拒绝创建")
    void createRejectsUnknownCompany() {
        when(companyRefMapper.selectById(99L)).thenReturn(null);
        InternshipApplyRequest request = new InternshipApplyRequest(
                99L, null, "Java 后端开发实习生", null,
                LocalDate.of(2026, 12, 16), LocalDate.of(2027, 3, 1), "说明");

        BizException exception = assertThrows(BizException.class,
                () -> service.createApplication(request, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verify(applicationMapper, never()).insert(any(InternshipApplication.class));
    }

    @Test
    @DisplayName("关联岗位与所选企业不一致时拒绝创建")
    void createRejectsJobCompanyMismatch() {
        CompanyRef company = new CompanyRef();
        company.setId(1L);
        company.setCompanyName("演示企业");
        company.setStatus(1);
        when(companyRefMapper.selectById(1L)).thenReturn(company);

        JobPost job = new JobPost();
        job.setId(10L);
        job.setCompanyId(2L);
        job.setJobName("Java 后端开发实习生");
        job.setStatus(JobStatus.PUBLISHED);
        when(jobPostMapper.selectById(10L)).thenReturn(job);

        InternshipApplyRequest request = new InternshipApplyRequest(
                1L, 10L, null, null,
                LocalDate.of(2026, 12, 16), LocalDate.of(2027, 3, 1), "说明");

        BizException exception = assertThrows(BizException.class,
                () -> service.createApplication(request, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verify(applicationMapper, never()).insert(any(InternshipApplication.class));
    }

    @Test
    @DisplayName("其他企业的 HR 不能审批本企业申请（跨企业越权 403）")
    void approveRejectsHrFromOtherCompany() {
        InternshipApplication app = application(InternshipStatus.IN_REVIEW);
        app.setCompanyId(1L);
        app.setMentorId(null);
        when(applicationMapper.selectById(1L)).thenReturn(app);
        when(instanceMapper.selectOne(any())).thenReturn(instance(WorkflowStatus.RUNNING, "COMPANY_REVIEW"));
        when(companyUserMapper.selectCompanyIdsByUserId(2L)).thenReturn(List.of(99L));

        JwtPrincipal hr = new JwtPrincipal(2L, "hr1", "HR", List.of("HR"), "jti-hr");
        BizException exception = assertThrows(BizException.class,
                () -> service.approve(1L, new ApprovalRequest("跨企业审批"), hr));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    @DisplayName("企业节点审批通过时审批 HR 认领为导师，未填姓名时用 HR 姓名补全")
    void approveAssignsHrAsMentor() {
        InternshipApplication app = application(InternshipStatus.IN_REVIEW);
        app.setCompanyId(1L);
        app.setMentorId(null);
        app.setMentorName(null);
        when(applicationMapper.selectById(1L)).thenReturn(app);
        when(instanceMapper.selectOne(any())).thenReturn(instance(WorkflowStatus.RUNNING, "COMPANY_REVIEW"));
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setId(1L);
        when(definitionMapper.selectOne(any())).thenReturn(definition);
        when(nodeMapper.selectOne(any())).thenReturn(node("COMPANY_REVIEW", "COUNSELOR_REVIEW"));
        when(instanceMapper.update(any(), any())).thenReturn(1);
        when(companyUserMapper.selectCompanyIdsByUserId(2L)).thenReturn(List.of(1L));
        when(sysUserMapper.selectById(2L)).thenReturn(user(2L, "演示企业HR"));

        JwtPrincipal hr = new JwtPrincipal(2L, "hr1", "HR", List.of("HR"), "jti-hr");
        service.approve(1L, new ApprovalRequest("同意"), hr);

        ArgumentCaptor<InternshipApplication> captor = ArgumentCaptor.forClass(InternshipApplication.class);
        verify(applicationMapper).updateById(captor.capture());
        assertEquals(2L, captor.getValue().getMentorId());
        assertEquals("演示企业HR", captor.getValue().getMentorName());
        verify(notificationService).create(1L, "INTERNSHIP_APPROVAL", "实习审批进度更新",
                "当前审批节点已通过，流程进入下一节点。", "INTERNSHIP", 1L);
    }

    @Test
    @DisplayName("学生已填写外部导师姓名时，审批认领不覆盖该姓名快照")
    void approveKeepsStudentMentorName() {
        InternshipApplication app = application(InternshipStatus.IN_REVIEW);
        app.setCompanyId(1L);
        app.setMentorId(null);
        app.setMentorName("张经理");
        when(applicationMapper.selectById(1L)).thenReturn(app);
        when(instanceMapper.selectOne(any())).thenReturn(instance(WorkflowStatus.RUNNING, "COMPANY_REVIEW"));
        WorkflowDefinition definition = new WorkflowDefinition();
        definition.setId(1L);
        when(definitionMapper.selectOne(any())).thenReturn(definition);
        when(nodeMapper.selectOne(any())).thenReturn(node("COMPANY_REVIEW", "COUNSELOR_REVIEW"));
        when(instanceMapper.update(any(), any())).thenReturn(1);
        when(companyUserMapper.selectCompanyIdsByUserId(2L)).thenReturn(List.of(1L));

        JwtPrincipal hr = new JwtPrincipal(2L, "hr1", "HR", List.of("HR"), "jti-hr");
        service.approve(1L, new ApprovalRequest("同意"), hr);

        ArgumentCaptor<InternshipApplication> captor = ArgumentCaptor.forClass(InternshipApplication.class);
        verify(applicationMapper).updateById(captor.capture());
        assertEquals(2L, captor.getValue().getMentorId());
        assertEquals("张经理", captor.getValue().getMentorName());
    }

    private static InternshipEvaluation evaluation(EvaluationType type, Long evaluatorId, String score) {
        InternshipEvaluation evaluation = new InternshipEvaluation();
        evaluation.setInternshipId(1L);
        evaluation.setEvaluatorType(type);
        evaluation.setEvaluatorId(evaluatorId);
        evaluation.setScore(new BigDecimal(score));
        evaluation.setCreatedAt(LocalDateTime.now());
        return evaluation;
    }

    private static SysUser user(Long id, String realName) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setRealName(realName);
        return user;
    }
}
