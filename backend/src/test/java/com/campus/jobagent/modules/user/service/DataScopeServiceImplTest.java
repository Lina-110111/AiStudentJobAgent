package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.mapper.CompanyUserMapper;
import com.campus.jobagent.modules.user.mapper.OrgClassMapper;
import com.campus.jobagent.modules.user.mapper.OrgCounselorClassMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserCollegeScopeMapper;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataScopeServiceImplTest {

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    @Mock
    private OrgClassMapper orgClassMapper;

    @Mock
    private OrgCounselorClassMapper counselorClassMapper;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    @Mock
    private CompanyUserMapper companyUserMapper;

    @Mock
    private SysUserCollegeScopeMapper userCollegeScopeMapper;

    private DataScopeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DataScopeServiceImpl(
                rolePermissionQueryService,
                orgClassMapper,
                counselorClassMapper,
                studentProfileMapper,
                companyUserMapper,
                userCollegeScopeMapper);
    }

    @Test
    void studentCanOnlyAccessSelf() {
        when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));

        DataScopeSnapshot scope = service.resolve(1L);

        assertEquals(Set.of(1L), scope.accessibleUserIds());
        assertTrue(scope.managedClassIds().isEmpty());
        assertTrue(scope.managedCollegeIds().isEmpty());
    }

    @Test
    void counselorCanAccessStudentsInManagedClasses() {
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("COUNSELOR"));
        when(counselorClassMapper.selectManagedClassIds(2L))
                .thenReturn(List.of(10L, 11L));
        when(studentProfileMapper.selectUserIdsByClassIds(List.of(10L, 11L)))
                .thenReturn(List.of(20L, 21L));

        DataScopeSnapshot scope = service.resolve(2L);

        assertEquals(Set.of(10L, 11L), scope.managedClassIds());
        assertEquals(Set.of(2L, 20L, 21L), scope.accessibleUserIds());
    }

    @Test
    void collegeAdminScopeIncludesStudentsCounselorsAndAdministrators() {
        when(rolePermissionQueryService.findRoleCodesByUserId(3L))
                .thenReturn(List.of("COLLEGE_ADMIN"));
        when(userCollegeScopeMapper.selectCollegeIdsByUserId(3L))
                .thenReturn(List.of(100L));
        when(studentProfileMapper.selectUserIdsByCollegeIds(List.of(100L)))
                .thenReturn(List.of(20L));
        when(userCollegeScopeMapper.selectUserIdsByCollegeIds(List.of(100L)))
                .thenReturn(List.of(4L));
        when(orgClassMapper.selectEnabledIdsByCollegeIds(List.of(100L)))
                .thenReturn(List.of(10L));
        when(studentProfileMapper.selectUserIdsByClassIds(List.of(10L)))
                .thenReturn(List.of(20L));
        when(counselorClassMapper.selectCounselorIdsByClassIds(List.of(10L)))
                .thenReturn(List.of(2L));

        DataScopeSnapshot scope = service.resolve(3L);

        assertEquals(Set.of(100L), scope.managedCollegeIds());
        assertEquals(Set.of(3L, 20L, 4L, 2L), scope.accessibleUserIds());
    }

    @Test
    void hrScopeUsesCompanyMembership() {
        when(rolePermissionQueryService.findRoleCodesByUserId(5L))
                .thenReturn(List.of("HR"));
        when(companyUserMapper.selectCompanyIdsByUserId(5L))
                .thenReturn(List.of(30L));
        when(companyUserMapper.selectUserIdsByCompanyIds(List.of(30L)))
                .thenReturn(List.of(5L, 6L));

        DataScopeSnapshot scope = service.resolve(5L);

        assertEquals(Set.of(30L), scope.companyIds());
        assertEquals(Set.of(5L, 6L), scope.accessibleUserIds());
        assertTrue(service.canAccessCompany(5L, 30L));
    }
}
