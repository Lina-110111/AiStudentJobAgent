package com.campus.jobagent.modules.dashboard.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.dashboard.dto.DashboardQuery;
import com.campus.jobagent.modules.dashboard.mapper.DashboardMapper;
import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentSummaryRow;
import com.campus.jobagent.modules.dashboard.vo.DashboardOverviewView;
import com.campus.jobagent.modules.dashboard.vo.PersonalDashboardView;
import com.campus.jobagent.modules.dashboard.vo.PersonalModuleStatView;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

    @Test
    void personalShouldOnlyUseOwnRealDataForStudent() {
        when(dataScopeService.resolve(2L)).thenReturn(snapshot(
                2L, Set.of("STUDENT"), Set.of(2L), Set.of(), Set.of()));
        when(dashboardMapper.selectSummary(anyList(), eq(false), any(), any()))
                .thenReturn(summary(2, 1, 0, 1, 0, 0, new BigDecimal("8000.00")));
        when(dashboardMapper.countTable(anyString())).thenReturn(0);

        PersonalDashboardView view = dashboardService.personal(2L, new DashboardQuery(null, null));

        assertEquals("SELF", view.scopeType());
        assertEquals(1, view.studentCount());
        assertEquals(2, view.employment().recordCount());
        assertEquals(2, view.employment().employedCount());
        assertEquals(100.0, view.employment().employmentRate());
        assertEquals("REAL", view.dataMode());
        assertNull(view.notice());
        assertFalse(view.modules().isEmpty());
        assertTrue(view.modules().stream().noneMatch(PersonalModuleStatView::available));
        verify(dashboardMapper, never()).selectSummary(anyList(), eq(true), any(), any());
    }

    @Test
    void personalShouldStayEmptyWithoutDemoFallbackForStudent() {
        when(dataScopeService.resolve(3L)).thenReturn(snapshot(
                3L, Set.of("STUDENT"), Set.of(3L), Set.of(), Set.of()));
        when(dashboardMapper.selectSummary(anyList(), eq(false), any(), any()))
                .thenReturn(summary(0, 0, 0, 0, 0, 0, null));
        when(dashboardMapper.countTable(anyString())).thenReturn(0);

        PersonalDashboardView view = dashboardService.personal(3L, new DashboardQuery(null, null));

        assertEquals(0, view.employment().recordCount());
        assertNotNull(view.notice());
        assertEquals("REAL", view.dataMode());
        verify(dashboardMapper, never()).selectSummary(anyList(), eq(true), any(), any());
    }

    @Test
    void personalShouldAggregateCounselorScopeStudentsAndModules() {
        when(dataScopeService.resolve(5L)).thenReturn(snapshot(
                5L, Set.of("COUNSELOR"), Set.of(5L, 11L, 12L), Set.of(1L), Set.of()));
        when(dashboardMapper.selectSummary(anyList(), eq(false), any(), any()))
                .thenReturn(summary(6, 3, 1, 1, 0, 1, new BigDecimal("7000.00")));
        when(dashboardMapper.countStudentsByUserIds(anyList())).thenReturn(2L);
        when(dashboardMapper.countTable("resume")).thenReturn(1);
        when(dashboardMapper.countResumeByUserIds(anyList())).thenReturn(4L);
        when(dashboardMapper.countTable("job_application")).thenReturn(0);
        when(dashboardMapper.countTable("interview_session")).thenReturn(0);
        when(dashboardMapper.countTable("internship_application")).thenReturn(0);

        PersonalDashboardView view = dashboardService.personal(5L, new DashboardQuery(null, null));

        assertEquals("COUNSELOR", view.scopeType());
        assertEquals(2, view.studentCount());
        assertEquals(6, view.employment().recordCount());
        assertEquals(4, view.employment().employedCount());
        PersonalModuleStatView resume = view.modules().stream()
                .filter(module -> "resume".equals(module.key()))
                .findFirst()
                .orElseThrow();
        assertTrue(resume.available());
        assertEquals(4L, resume.count());
        assertTrue(resume.count() != null);
    }

    @Test
    void personalShouldRejectRoleWithoutPersonalScope() {
        when(dataScopeService.resolve(9L)).thenReturn(snapshot(
                9L, Set.of("HR"), Set.of(9L), Set.of(), Set.of()));

        assertThrows(BizException.class,
                () -> dashboardService.personal(9L, new DashboardQuery(null, null)));
    }

    private DataScopeSnapshot snapshot(
            Long userId,
            Set<String> roles,
            Set<Long> accessibleUserIds,
            Set<Long> managedClassIds,
            Set<Long> managedCollegeIds) {
        return new DataScopeSnapshot(
                userId, roles, accessibleUserIds, managedClassIds, managedCollegeIds, Set.of());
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
