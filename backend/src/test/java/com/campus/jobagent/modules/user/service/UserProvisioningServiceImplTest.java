package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.auth.service.PasswordService;
import com.campus.jobagent.modules.user.dto.InvitationAcceptRequest;
import com.campus.jobagent.modules.user.dto.NonStudentUserRequest;
import com.campus.jobagent.modules.user.dto.UserDataScopeUpdateRequest;
import com.campus.jobagent.modules.user.dto.UserRoleAssignRequest;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserInvitation;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import com.campus.jobagent.modules.user.mapper.UserAdministrationMapper;
import com.campus.jobagent.modules.user.mapper.UserInvitationMapper;
import com.campus.jobagent.modules.user.mapper.projection.ScopeOptionRow;
import com.campus.jobagent.modules.user.vo.AdminUserCreatedView;
import com.campus.jobagent.modules.user.vo.InvitationAcceptView;
import com.campus.jobagent.modules.user.vo.UserInvitationView;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProvisioningServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-18T00:00:00Z"), ZoneId.of("Asia/Shanghai"));

    @Mock private SysUserMapper userMapper;
    @Mock private SysRoleMapper roleMapper;
    @Mock private SysUserRoleMapper userRoleMapper;
    @Mock private UserAdministrationMapper administrationMapper;
    @Mock private UserInvitationMapper invitationMapper;
    @Mock private RolePermissionQueryService rolePermissionQueryService;
    @Mock private UserAdminService userAdminService;
    @Mock private PasswordService passwordService;
    @Mock private HmacSha256Service hmacSha256Service;
    @Mock private AuthAuditService auditService;

    private UserProvisioningServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserProvisioningServiceImpl(
                userMapper, roleMapper, userRoleMapper, administrationMapper,
                invitationMapper, rolePermissionQueryService, userAdminService,
                passwordService, hmacSha256Service, auditService, CLOCK);
    }

    @Test
    void adminCanCreateEnabledNonStudentWithTemporaryPassword() {
        SysRole hr = role(3L, "HR");
        when(roleMapper.findEnabledByRoleCode("HR")).thenReturn(hr);
        when(passwordService.encode(anyString())).thenReturn("bcrypt-hash");
        doAnswer(invocation -> {
            ((SysUser) invocation.getArgument(0)).setId(15L);
            return 1;
        }).when(userMapper).insert(any(SysUser.class));

        AdminUserCreatedView result = service.createNonStudentUser(
                request("hr_new", List.of("HR")), 1L, "127.0.0.1", "test");

        assertEquals(15L, result.userId());
        assertFalse(result.temporaryPassword().isBlank());
        assertTrue(result.mustChangePassword());
        ArgumentCaptor<SysUser> userCaptor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(userCaptor.capture());
        assertEquals(1, userCaptor.getValue().getStatus());
        assertEquals(1, userCaptor.getValue().getMustChangePassword());
        verify(userRoleMapper).insert(any(SysUserRole.class));
    }

    @Test
    void publicRoleEscalationByCreatingStudentThroughAdminEndpointIsRejected() {
        assertThrows(BizException.class, () -> service.createNonStudentUser(
                request("student_new", List.of("STUDENT")), 1L, "127.0.0.1", "test"));
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void inviteStoresOnlyTokenHashAndWaitsForAcceptance() {
        SysRole counselor = role(2L, "COUNSELOR");
        when(roleMapper.findEnabledByRoleCode("COUNSELOR")).thenReturn(counselor);
        when(passwordService.encode(anyString())).thenReturn("unusable-hash");
        doAnswer(invocation -> {
            ((SysUser) invocation.getArgument(0)).setId(16L);
            return 1;
        }).when(userMapper).insert(any(SysUser.class));
        when(hmacSha256Service.hash(anyString())).thenReturn("a".repeat(64));

        UserInvitationView result = service.inviteNonStudentUser(
                request("counselor_new", List.of("COUNSELOR")), 1L, "127.0.0.1", "test");

        assertNotNull(result.invitationToken());
        assertNotEquals(result.invitationToken(), "a".repeat(64));
        ArgumentCaptor<SysUserInvitation> captor =
                ArgumentCaptor.forClass(SysUserInvitation.class);
        verify(invitationMapper).insert(captor.capture());
        assertEquals("a".repeat(64), captor.getValue().getTokenHash());
        assertEquals("ACTIVE", captor.getValue().getStatus());
        ArgumentCaptor<SysUser> userCaptor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(userCaptor.capture());
        assertEquals(0, userCaptor.getValue().getStatus());
    }

    @Test
    void acceptedInvitationActivatesAccountOnce() {
        SysUserInvitation invitation = invitation("ACTIVE");
        SysUser invited = user(2L, 0);
        when(hmacSha256Service.hash("raw-token")).thenReturn("hash-token");
        when(invitationMapper.selectForUpdateByTokenHash("hash-token")).thenReturn(invitation);
        when(userMapper.selectById(2L)).thenReturn(invited);
        when(passwordService.encode("StrongPass#2026")).thenReturn("new-hash");
        when(userMapper.activateInvitedUser(eq(2L), eq("new-hash"), any())).thenReturn(1);
        when(invitationMapper.markUsed(eq(8L), any())).thenReturn(1);
        when(rolePermissionQueryService.findRoleCodesByUserId(2L)).thenReturn(List.of("HR"));

        InvitationAcceptView result = service.acceptInvitation(
                new InvitationAcceptRequest("raw-token", "StrongPass#2026"),
                "127.0.0.1", "test");

        assertEquals(1, result.status());
        assertEquals(List.of("HR"), result.roleCodes());
        verify(userMapper).activateInvitedUser(eq(2L), eq("new-hash"), any());
        verify(invitationMapper).markUsed(eq(8L), any());
    }

    @Test
    void usedInvitationCannotBeAcceptedAgain() {
        SysUserInvitation invitation = invitation("USED");
        when(hmacSha256Service.hash("raw-token")).thenReturn("hash-token");
        when(invitationMapper.selectForUpdateByTokenHash("hash-token")).thenReturn(invitation);

        assertThrows(BizException.class, () -> service.acceptInvitation(
                new InvitationAcceptRequest("raw-token", "StrongPass#2026"), null, null));
        verify(userMapper, never()).activateInvitedUser(any(), any(), any());
    }

    @Test
    void cannotRemoveLastAdministratorRole() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, 1));
        when(roleMapper.findEnabledByRoleCode("HR")).thenReturn(role(3L, "HR"));
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("COLLEGE_ADMIN"));
        when(userMapper.countActiveUsersWithRole("COLLEGE_ADMIN")).thenReturn(1);

        assertThrows(BizException.class, () -> service.assignRoles(
                1L, 2L, new UserRoleAssignRequest(List.of("HR")), null, null));
        verify(userRoleMapper, never()).delete(any());
    }

    @Test
    void dataScopeRejectsClassAssignmentWhenTargetIsNotCounselor() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, 1));
        when(rolePermissionQueryService.findRoleCodesByUserId(2L)).thenReturn(List.of("HR"));

        assertThrows(BizException.class, () -> service.updateDataScope(
                1L, 2L,
                new UserDataScopeUpdateRequest(List.of(1L), List.of(), List.of()),
                null, null));
        verify(administrationMapper, never()).deleteCounselorClasses(any());
    }

    @Test
    void dataScopeReplacesRoleRelations() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, 1));
        when(rolePermissionQueryService.findRoleCodesByUserId(2L))
                .thenReturn(List.of("COUNSELOR"));
        ScopeOptionRow option = new ScopeOptionRow();
        option.setId(1L);
        option.setName("计算机 1 班");
        when(administrationMapper.selectClassOptions()).thenReturn(List.of(option));

        service.updateDataScope(
                1L, 2L,
                new UserDataScopeUpdateRequest(List.of(1L), List.of(), List.of()),
                "127.0.0.1", "test");

        verify(administrationMapper).deleteCounselorClasses(2L);
        verify(administrationMapper).insertCounselorClass(2L, 1L);
        verify(administrationMapper).deleteCollegeScopes(2L);
        verify(administrationMapper).deleteCompanyUsers(2L);
        verify(auditService).record(
                eq(1L), eq("USER_DATA_SCOPE_UPDATED"), eq("USER"), eq(2L),
                anyMap(), eq("127.0.0.1"), eq("test"));
    }

    private NonStudentUserRequest request(String username, List<String> roles) {
        return new NonStudentUserRequest(
                username, "测试人员", null, username + "@example.com", roles);
    }

    private SysRole role(Long id, String code) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleCode(code);
        role.setRoleName(code);
        role.setStatus(1);
        return role;
    }

    private SysUser user(Long id, int status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername("user" + id);
        user.setRealName("用户" + id);
        user.setStatus(status);
        return user;
    }

    private SysUserInvitation invitation(String status) {
        SysUserInvitation invitation = new SysUserInvitation();
        invitation.setId(8L);
        invitation.setUserId(2L);
        invitation.setStatus(status);
        invitation.setExpiresAt(LocalDateTime.now(CLOCK).plusHours(1));
        return invitation;
    }
}
