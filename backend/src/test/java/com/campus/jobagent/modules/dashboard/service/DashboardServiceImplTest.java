package com.campus.jobagent.modules.dashboard.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.dashboard.dto.DashboardQuery;
import com.campus.jobagent.modules.dashboard.mapper.DashboardMapper;
import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentSummaryRow;
import com.campus.jobagent.modules.dashboard.vo.DashboardOverviewView;
import com.campus.jobagent.modules.user.service.DataScopeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private DashboardMapper dashboardMapper;

    @Mock
    private DataScopeService dataScopeService;

    private DashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardServiceImpl(dashboardMapper, dataScopeService);
    }

    @Test
    void shouldFallBackToDemoDataWhenNoAccessibleRecords() {
        when(dataScopeService.getAccessibleUserIds(1L)).thenReturn(Set.of(1L));
        when(dashboardMapper.selectSummary(anyList(), eq(false), any(), any()))
                .thenReturn(summary(0, 0, 0, 0, 0, 0, null));
        when(dashboardMapper.selectSummary(anyList(), eq(true), any(), any()))
                .thenReturn(summary(240, 144, 24, 24, 24, 24, new BigDecimal("9000.00")));

        DashboardOverviewView view = dashboardService.overview(1L, new DashboardQuery(null, null));

        assertTrue(view.demoData());
        assertEquals("DEMO", view.dataMode());
        assertEquals(240, view.totalRecords());
        assertEquals(192, view.employmentTotal());
        assertEquals(80.0, view.employmentRate());
        assertEquals(new BigDecimal("9000.00"), view.averageSalary());
    }

    @Test
    void shouldUseRealDataWhenAccessibleRecordsExist() {
        when(dataScopeService.getAccessibleUserIds(2L)).thenReturn(Set.of(2L, 3L));
        when(dashboardMapper.selectSummary(anyList(), eq(false), any(), any()))
                .thenReturn(summary(10, 5, 1, 1, 1, 2, new BigDecimal("7200.00")));

        DashboardOverviewView view = dashboardService.overview(2L, new DashboardQuery(null, null));

        assertTrue(!view.demoData());
        assertEquals("REAL", view.dataMode());
        assertEquals(10, view.totalRecords());
        assertEquals(70.0, view.employmentRate());
    }

    @Test
    void shouldRejectReversedDateRange() {
        DashboardQuery query = new DashboardQuery(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 1, 1));

        assertThrows(BizException.class, () -> dashboardService.overview(1L, query));
    }

    private EmploymentSummaryRow summary(
            long total,
            long employed,
            long furtherStudy,
            long flexible,
            long entrepreneur,
            long unemployed,
            BigDecimal averageSalary) {
        EmploymentSummaryRow row = new EmploymentSummaryRow();
        row.setTotal(total);
        row.setEmployedCount(employed);
        row.setFurtherStudyCount(furtherStudy);
        row.setFlexibleCount(flexible);
        row.setEntrepreneurCount(entrepreneur);
        row.setUnemployedCount(unemployed);
        row.setVerifiedCount(total);
        row.setAverageSalary(averageSalary);
        return row;
    }
}
