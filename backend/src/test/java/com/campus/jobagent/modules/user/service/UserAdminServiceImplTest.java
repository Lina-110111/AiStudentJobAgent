package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.auth.entity.AuthLoginLog;
import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.mapper.AuthLoginLogMapper;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.auth.service.PasswordService;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.user.dto.UserPageQuery;
import com.campus.jobagent.modules.user.dto.AdminUserUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserLogPageQuery;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.mapper.OrgClassMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import com.campus.jobagent.modules.user.vo.PasswordResetResultView;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import com.campus.jobagent.modules.user.vo.UserDetailView;
import com.campus.jobagent.modules.user.vo.UserListItemView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T05:00:00Z"),
            ZoneId.of("Asia/Shanghai"));

    @Mock
    private SysUserMapper userMapper;

    @Mock
    private SysRoleMapper roleMapper;

    @Mock
    private SysUserRoleMapper userRoleMapper;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    @Mock
    private OrgClassMapper orgClassMapper;

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    @Mock
    private DataScopeService dataScopeService;

    @Mock
    private AuthAuditService auditService;

    @Mock
    private PasswordService passwordService;

    @Mock
    private TokenSessionService tokenSessionService;

    @Mock
    private AuthLoginLogMapper loginLogMapper;

    @Mock
    private AuthOperationLogMapper operationLogMapper;

    private UserAdminServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserAdminServiceImpl(
                userMapper,
                roleMapper,
                userRoleMapper,
                studentProfileMapper,
                orgClassMapper,
                rolePermissionQueryService,
                dataScopeService,
                auditService,
                passwordService,
                tokenSessionService,
                loginLogMapper,
                operationLogMapper,
                CLOCK);
        lenient().when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));
    }

    @Test
    void pageUsesDataScopeAndReturnsRoleInformation() {
        Page<SysUser> page = new Page<>(1, 10);
        page.setTotal(2);
        page.setRecords(List.of(user(2L, "student02"), user(3L, "student03")));
        when(dataScopeService.getAccessibleUserIds(1L))
                .thenReturn(Set.of(2L, 3L));
        when(userMapper.selectAdminPage(
                any(),
                anyList(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull()))
                .thenReturn(page);

        SysUserRole link2 = new SysUserRole();
        link2.setUserId(2L);
        link2.setRoleId(10L);
        SysUserRole link3 = new SysUserRole();
        link3.setUserId(3L);
        link3.setRoleId(10L);
        when(userRoleMapper.selectByUserIds(List.of(2L, 3L)))
                .thenReturn(List.of(link2, link3));
        SysRole role = new SysRole();
        role.setId(10L);
        role.setRoleCode("STUDENT");
        role.setRoleName("学生");
        role.setStatus(1);
        when(roleMapper.selectByIds(Set.of(10L))).thenReturn(List.of(role));

        PageResult<UserListItemView> result = service.page(
                1L,
                new UserPageQuery(1, 10, null, null, null, null, null, null));

        assertEquals(2, result.total());
        assertEquals("STUDENT", result.records().get(0).roles().get(0).roleCode());
    }

    @Test
    void detailRejectsUserOutsideDataScope() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "target"));
        when(dataScopeService.canAccessUser(1L, 9L)).thenReturn(false);

        assertThrows(BizException.class, () -> service.detail(1L, 9L));
        verify(rolePermissionQueryService, never()).findRolesByUserId(9L);
    }

    @Test
    void disableUserRevokesAllSessionsAndAudits() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "student02"));
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("STUDENT"));
        when(userMapper.updateStatus(2L, 0)).thenReturn(1);
        when(tokenSessionService.revokeAllByUserId(
                eq(2L), eq("USER_DISABLED"), eq(1L), any(), any()))
                .thenReturn(2);

        service.updateStatus(1L, 2L, 0, "127.0.0.1", "test-agent");

        verify(userMapper).updateStatus(2L, 0);
        verify(tokenSessionService).revokeAllByUserId(
                eq(2L), eq("USER_DISABLED"), eq(1L), any(), any());
        verify(auditService).record(
                eq(1L),
                eq("USER_DISABLED"),
                eq("USER"),
                eq(2L),
                anyMap(),
                any(),
                any());
    }

    @Test
    void cannotDisableOwnAccount() {
        assertThrows(BizException.class,
                () -> service.updateStatus(1L, 1L, 0, null, null));
        verify(userMapper, never()).updateStatus(any(), any());
    }

    @Test
    void resetPasswordReturnsTemporaryPasswordAndRevokesSessions() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "student02"));
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        when(passwordService.encode(anyString())).thenReturn("bcrypt-hash");
        when(userMapper.resetPassword(eq(2L), eq("bcrypt-hash"), any()))
                .thenReturn(1);
        when(tokenSessionService.revokeAllByUserId(
                eq(2L), eq("ADMIN_PASSWORD_RESET"), eq(1L), any(), any()))
                .thenReturn(3);

        PasswordResetResultView result = service.resetPassword(
                1L, 2L, "127.0.0.1", "test-agent");

        assertFalse(result.temporaryPassword().isBlank());
        assertTrue(result.mustChangePassword());
        assertEquals(3, result.revokedSessionCount());
        assertFalse(result.toString().contains(result.temporaryPassword()));
        verify(auditService).record(
                eq(1L),
                eq("USER_PASSWORD_RESET"),
                eq("USER"),
                eq(2L),
                anyMap(),
                any(),
                any());
    }

    @Test
    void adminCanUpdateManagedStudentProfile() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "student02"));
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        when(rolePermissionQueryService.findRolesByUserId(2L))
                .thenReturn(List.of(new RoleSummaryView(10L, "STUDENT", "学生")));
        StudentProfile profile = new StudentProfile();
        profile.setUserId(2L);
        profile.setStudentNo("20240002");
        profile.setClassId(3L);
        when(studentProfileMapper.selectByUserId(2L)).thenReturn(profile);
        when(userMapper.updateManagedProfile(2L, "更新姓名", "13900000000"))
                .thenReturn(1);
        when(studentProfileMapper.updateManagedProfile(
                eq(2L),
                eq("20240002"),
                eq(3L),
                eq("本科"),
                eq(2028),
                eq("Java"),
                eq("后端开发")))
                .thenReturn(1);
        when(dataScopeService.resolve(2L)).thenReturn(new DataScopeSnapshot(
                2L, Set.of("STUDENT"), Set.of(2L), Set.of(), Set.of(), Set.of()));

        UserDetailView result = service.update(
                1L,
                2L,
                new AdminUserUpdateRequest(
                        "更新姓名",
                        "13900000000",
                        "20240002",
                        3L,
                        "本科",
                        2028,
                        "Java",
                        "后端开发"),
                "127.0.0.1",
                "test-agent");

        assertEquals("20240002", result.studentProfile().studentNo());
        verify(auditService).record(
                eq(1L),
                eq("USER_PROFILE_UPDATED"),
                eq("USER"),
                eq(2L),
                anyMap(),
                any(),
                any());
    }

    @Test
    void cannotDisableLastActiveCollegeAdministrator() {
        SysUser admin = user(2L, "admin02");
        when(userMapper.selectById(2L)).thenReturn(admin);
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("COLLEGE_ADMIN"));
        when(userMapper.countActiveUsersWithRole("COLLEGE_ADMIN")).thenReturn(1);

        assertThrows(BizException.class,
                () -> service.updateStatus(1L, 2L, 0, null, null));
        verify(userMapper, never()).updateStatus(2L, 0);
    }

    @Test
    void returnsPagedLoginLogsWithoutAccountHash() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "student02"));
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        Page<AuthLoginLog> page = new Page<>(1, 10);
        page.setTotal(1);
        AuthLoginLog log = new AuthLoginLog();
        log.setId(1L);
        log.setUserId(2L);
        log.setResult("SUCCESS");
        log.setAccountHash("must-not-expose");
        page.setRecords(List.of(log));
        when(loginLogMapper.selectPageByUserId(any(), eq(2L)))
                .thenReturn(page);

        PageResult<com.campus.jobagent.modules.user.vo.LoginLogView> result =
                service.loginLogs(1L, 2L, new UserLogPageQuery(1, 10));

        assertEquals(1, result.total());
        assertFalse(result.records().get(0).toString().contains("must-not-expose"));
    }

    @Test
    void returnsPagedOperationLogs() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "student02"));
        when(dataScopeService.canAccessUser(1L, 2L)).thenReturn(true);
        Page<AuthOperationLog> page = new Page<>(1, 10);
        page.setTotal(1);
        AuthOperationLog log = new AuthOperationLog();
        log.setId(5L);
        log.setOperatorUserId(1L);
        log.setOperationType("USER_DISABLED");
        page.setRecords(List.of(log));
        when(operationLogMapper.selectPageForUser(any(), eq(2L)))
                .thenReturn(page);

        PageResult<com.campus.jobagent.modules.user.vo.OperationLogView> result =
                service.operationLogs(1L, 2L, new UserLogPageQuery(1, 10));

        assertEquals("USER_DISABLED", result.records().get(0).operationType());
    }

    private SysUser user(Long id, String username) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName("测试用户");
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now(CLOCK));
        return user;
    }
}
