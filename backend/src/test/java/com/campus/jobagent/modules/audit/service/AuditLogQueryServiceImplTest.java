package com.campus.jobagent.modules.audit.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.audit.dto.OperationLogQuery;
import com.campus.jobagent.modules.audit.mapper.AuditLogQueryMapper;
import com.campus.jobagent.modules.audit.service.impl.AuditLogQueryServiceImpl;
import com.campus.jobagent.modules.audit.vo.OperationLogRow;
import com.campus.jobagent.modules.audit.vo.OperationLogSummary;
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
 * <p>Mapper 用 Mockito 打桩，只验证服务层的参数归一化与边界处理：
 * 默认分页、关键字去空格、结果值翻译、时间宽松解析、时间区间校验、空统计兜底。
 */
class AuditLogQueryServiceImplTest {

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
        service.page(query(null, null, 4L, " FILE.UPLOAD_CHUNK ", null, "SUCCESS", "  be3fc70b  ", null, null));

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

        service.page(query(1, 20, null, null, null, "FAILURE", null, "2026-12-20", "2026-12-20"));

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
                "2026-12-20T08:30:00", "2026-12-20 09:45:12"));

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

        service.page(query(1, 10, null, null, null, null, null, "上周", null));

        verify(mapper).selectLogPage(any(), any(), any(), any(), any(), any(),
                startCaptor.capture(), eq(null));

        assertThat(startCaptor.getValue()).isNull();
    }

    @Test
    @DisplayName("开始时间晚于结束时间直接拒绝，不查库")
    void rejectsInvertedTimeRange() {
        assertThrows(BizException.class, () -> service.page(query(1, 10, null, null, null, null, null,
                "2026-12-21 00:00:00", "2026-12-20 00:00:00")));

        verify(mapper, org.mockito.Mockito.never())
                .selectLogPage(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("统计为空时返回 0 而不是 null，前端不用做空判断")
    void summaryFallsBackToZero() {
        when(mapper.selectSummary(any())).thenReturn(null);

        OperationLogSummary summary = service.summary();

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

        PageResult<OperationLogRow> result = service.page(query(2, 5, null, null, null, null, null, null, null));

        assertThat(result.total()).isEqualTo(11);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(5);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).getId()).isEqualTo(9L);
    }
}
