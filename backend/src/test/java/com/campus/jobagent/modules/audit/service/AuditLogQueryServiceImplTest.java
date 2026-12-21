package com.campus.jobagent.modules.audit.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.mapper.AuditLogQueryMapper;
import com.campus.jobagent.modules.audit.service.impl.AuditLogQueryServiceImpl;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 操作日志中心查询服务单测（成员2：文件安全与日志）。
 *
 * <p>Mapper 用 Mockito 打桩，验证服务层的参数归一化、边界处理和数据范围收敛：
 * 默认分页、关键字去空格、结果值翻译、时间宽松解析、时间区间校验、空统计兜底，
 * 以及"管理员/辅导员看全部、HR/学生被强制收敛到自己"的权限规则。
 */
class AuditLogQueryServiceImplTest {

    /** 管理员 id 故意取 99，和前端传的 4 区分开，便于断言筛选条件被保留。 */
    private static final JwtPrincipal ADMIN =
            new JwtPrincipal(99L, "admin_demo", "COLLEGE_ADMIN", List.of("COLLEGE_ADMIN"), "jti-admin");
    private static final JwtPrincipal COUNSELOR =
            new JwtPrincipal(2L, "counselor_demo", "COUNSELOR", List.of("COUNSELOR"), "jti-counselor");
    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(1L, "student_demo", "STUDENT", List.of("STUDENT"), "jti-student");
    private static final JwtPrincipal HR =
            new JwtPrincipal(3L, "hr_demo", "HR", List.of("HR"), "jti-hr");

    private AuditLogQueryMapper mapper;
    private AuditLogQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(AuditLogQueryMapper.class);
        service = new AuditLogQueryServiceImpl(mapper);
    }

    private void stubEmptyPage() {
        Page<OperationLogRow> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0);
        when(mapper.selectLogPage(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(page);
    }

    private OperationLogQuery query(Integer page, Integer size, Long operatorUserId, String operationType,
                                    String targetType, String result, String keyword,
                                    String startTime, String endTime) {
        return new OperationLogQuery(page, size, operatorUserId, operationType, targetType,
                result, keyword, startTime, endTime);
    }

    @Test
    @DisplayName("空条件走默认分页，关键字去空格，SUCCESS 翻译成 detail_json 里的 true")
    void appliesDefaultsAndNormalizesFilters() {
        stubEmptyPage();
        service.page(query(null, null, 4L, " FILE.UPLOAD_CHUNK ", null, "SUCCESS", "  be3fc70b  ", null, null),
                ADMIN);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Page<OperationLogRow>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<String> operationTypeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> successCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keywordCaptor = ArgumentCaptor.forClass(String.class);

        verify(mapper).selectLogPage(pageCaptor.capture(), eq(4L), operationTypeCaptor.capture(),
                eq(null), successCaptor.capture(), keywordCaptor.capture(), eq(null), eq(null));

        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(1L);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10L);
        assertThat(operationTypeCaptor.getValue()).isEqualTo("FILE.UPLOAD_CHUNK");
        assertThat(successCaptor.getValue()).isEqualTo("true");
        assertThat(keywordCaptor.getValue()).isEqualTo("be3fc70b");
    }

    @Test
    @DisplayName("FAILURE 翻译成 false，纯日期结束时间补到当天 23:59:59")
    void translatesFailureAndExpandsDates() {
        stubEmptyPage();

        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<String> successCaptor = ArgumentCaptor.forClass(String.class);

        service.page(query(1, 20, null, null, null, "FAILURE", null, "2026-12-20", "2026-12-20"), ADMIN);

        verify(mapper).selectLogPage(any(), eq(null), eq(null), eq(null),
                successCaptor.capture(), eq(null), startCaptor.capture(), endCaptor.capture());

        assertThat(successCaptor.getValue()).isEqualTo("false");
        assertThat(startCaptor.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 20, 0, 0, 0));
        assertThat(endCaptor.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 20, 23, 59, 59));
    }

    @Test
    @DisplayName("时间格式宽泛：ISO 的 T 分隔与带秒的时间都能解析")
    void parsesIsoAndSecondPrecisionTime() {
        stubEmptyPage();
        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCaptor = ArgumentCaptor.forClass(LocalDateTime.class);

        service.page(query(1, 10, null, null, null, null, null,
                "2026-12-20T08:30:00", "2026-12-20 09:45:12"), ADMIN);

        verify(mapper).selectLogPage(any(), any(), any(), any(), any(), any(),
                startCaptor.capture(), endCaptor.capture());

        assertThat(startCaptor.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 20, 8, 30, 0));
        assertThat(endCaptor.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 20, 9, 45, 12));
    }

    @Test
    @DisplayName("无法解析的时间不抛异常，按不过滤处理")
    void ignoresUnparseableTime() {
        stubEmptyPage();
        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);

        service.page(query(1, 10, null, null, null, null, null, "上周", null), ADMIN);

        verify(mapper).selectLogPage(any(), any(), any(), any(), any(), any(),
                startCaptor.capture(), eq(null));

        assertThat(startCaptor.getValue()).isNull();
    }

    @Test
    @DisplayName("开始时间晚于结束时间直接拒绝，不查库")
    void rejectsInvertedTimeRange() {
        assertThrows(BizException.class, () -> service.page(query(1, 10, null, null, null, null, null,
                "2026-12-21 00:00:00", "2026-12-20 00:00:00"), ADMIN));

        verify(mapper, org.mockito.Mockito.never())
                .selectLogPage(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("统计为空时返回 0 而不是 null，前端不用做空判断")
    void summaryFallsBackToZero() {
        when(mapper.selectSummary(any(), any())).thenReturn(null);

        OperationLogSummary summary = service.summary(ADMIN);

        assertThat(summary.getTotalAll()).isZero();
        assertThat(summary.getTodayTotal()).isZero();
        assertThat(summary.getTodayFailed()).isZero();
        assertThat(summary.getTodayAvgCostMs()).isZero();
    }

    @Test
    @DisplayName("分页结果原样透出 total / page / size")
    void passesThroughPageMetadata() {
        Page<OperationLogRow> page = new Page<>(2, 5);
        OperationLogRow row = new OperationLogRow();
        row.setId(9L);
        page.setRecords(List.of(row));
        page.setTotal(11);
        when(mapper.selectLogPage(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(page);

        PageResult<OperationLogRow> result =
                service.page(query(2, 5, null, null, null, null, null, null, null), ADMIN);

        assertThat(result.total()).isEqualTo(11);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(5);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).getId()).isEqualTo(9L);
    }

    @Test
    @DisplayName("学生传别人的操作人ID无效，被强制覆盖成自己")
    void studentCannotPeekOtherOperator() {
        stubEmptyPage();

        service.page(query(1, 10, 99L, null, null, null, null, null, null), STUDENT);

        verify(mapper).selectLogPage(any(), eq(1L), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("企业 HR 同样只能看自己的")
    void hrIsAlsoRestrictedToSelf() {
        stubEmptyPage();

        service.page(query(1, 10, null, null, null, null, null, null, null), HR);

        verify(mapper).selectLogPage(any(), eq(3L), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("辅导员和管理员拥有全量范围，可以按任意操作人筛选")
    void counselorAndAdminKeepFullScope() {
        stubEmptyPage();

        assertThat(service.hasFullScope(COUNSELOR)).isTrue();
        assertThat(service.hasFullScope(ADMIN)).isTrue();
        assertThat(service.hasFullScope(STUDENT)).isFalse();
        assertThat(service.hasFullScope(HR)).isFalse();
    }

    @Test
    @DisplayName("统计跟着范围收敛：管理员看全校，学生只看自己")
    void summaryRespectsScope() {
        when(mapper.selectSummary(any(), any())).thenReturn(new OperationLogSummary());

        service.summary(ADMIN);
        verify(mapper).selectSummary(any(), eq(null));

        service.summary(STUDENT);
        verify(mapper).selectSummary(any(), eq(1L));
    }

    @Test
    @DisplayName("拿不到当前用户时直接拒绝，绝不退化成查全部")
    void rejectsWhenPrincipalMissing() {
        assertThrows(BizException.class, () -> service.page(
                query(1, 10, null, null, null, null, null, null, null), null));

        verify(mapper, org.mockito.Mockito.never())
                .selectLogPage(any(), any(), any(), any(), any(), any(), any(), any());
    }
}
