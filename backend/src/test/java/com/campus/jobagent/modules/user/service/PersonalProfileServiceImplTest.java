package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.service.AuthAuditService;
import com.campus.jobagent.modules.user.dto.SelfProfileUpdateRequest;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.vo.RoleSummaryView;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import com.campus.jobagent.modules.user.vo.UserProfileView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PersonalProfileServiceImplTest {

    @Mock
    private UserQueryService userQueryService;

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    @Mock
    private SysUserMapper userMapper;

    @Mock
    private AuthAuditService auditService;

    private PersonalProfileServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PersonalProfileServiceImpl(
                userQueryService,
                rolePermissionQueryService,
                studentProfileMapper,
                userMapper,
                auditService);
        when(userQueryService.findById(1L)).thenReturn(Optional.of(activeUser()));
    }

    @Test
    void studentCanUpdateSafePersonalAndProfileFields() {
        when(rolePermissionQueryService.findRolesByUserId(1L))
                .thenReturn(List.of(new RoleSummaryView(1L, "STUDENT", "学生")));
        StudentProfile profile = studentProfile();
        when(studentProfileMapper.selectByUserId(1L)).thenReturn(profile);
        when(userMapper.updateManagedProfile(1L, "新姓名", "13900000000"))
                .thenReturn(1);
        when(studentProfileMapper.updateSelfProfile(
                eq(1L), eq("本科"), eq(2028), eq("Java"), eq("后端开发")))
                .thenReturn(1);

        UserProfileView result = service.updateProfile(
                1L,
                new SelfProfileUpdateRequest(
                        "新姓名",
                        "13900000000",
                        "本科",
                        2028,
                        "Java",
                        "后端开发"),
                "127.0.0.1",
                "test-agent");

        assertEquals("STUDENT", result.roles().get(0).roleCode());
        verify(studentProfileMapper).updateSelfProfile(
                eq(1L), eq("本科"), eq(2028), eq("Java"), eq("后端开发"));
        verify(auditService).record(
                eq(1L),
                eq("SELF_PROFILE_UPDATED"),
                eq("USER"),
                eq(1L),
                anyMap(),
                any(),
                any());
    }

    @Test
    void nonStudentCannotChangeStudentProfileFields() {
        when(rolePermissionQueryService.findRolesByUserId(1L))
                .thenReturn(List.of(new RoleSummaryView(2L, "HR", "企业 HR")));
        when(studentProfileMapper.selectByUserId(1L)).thenReturn(null);

        assertThrows(BizException.class, () -> service.updateProfile(
                1L,
                new SelfProfileUpdateRequest(
                        "企业用户", null, "本科", null, null, null),
                null,
                null));
        verify(userMapper, never()).updateManagedProfile(any(), any(), any());
    }

    @Test
    void returnedProfileDoesNotExposePasswordHash() {
        when(rolePermissionQueryService.findRolesByUserId(1L))
                .thenReturn(List.of(new RoleSummaryView(1L, "STUDENT", "学生")));
        when(studentProfileMapper.selectByUserId(1L)).thenReturn(studentProfile());

        UserProfileView result = service.getProfile(1L);

        assertFalse(result.toString().contains("passwordHash"));
        assertEquals("20240001", result.studentProfile().studentNo());
    }

    private UserAccountView activeUser() {
        return new UserAccountView(
                1L,
                "student01",
                "张同学",
                "13800000000",
                "student@example.com",
                LocalDateTime.now(),
                1,
                false);
    }

    private StudentProfile studentProfile() {
        StudentProfile profile = new StudentProfile();
        profile.setUserId(1L);
        profile.setStudentNo("20240001");
        profile.setClassId(3L);
        profile.setEducation("本科");
        profile.setGraduationYear(2028);
        profile.setSkills("Java");
        profile.setJobIntention("后端开发");
        return profile;
    }
}
