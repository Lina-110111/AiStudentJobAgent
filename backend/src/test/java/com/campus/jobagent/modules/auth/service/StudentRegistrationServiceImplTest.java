package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.dto.RegisterCommand;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.vo.RegisterResultView;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import com.campus.jobagent.modules.user.entity.SysRole;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysRoleMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentRegistrationServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));

    @Mock
    private CaptchaService captchaService;

    @Mock
    private EmailCodeService emailCodeService;

    @Mock
    private PasswordService passwordService;

    @Mock
    private SysUserMapper userMapper;

    @Mock
    private SysRoleMapper roleMapper;

    @Mock
    private SysUserRoleMapper userRoleMapper;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    private StudentRegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StudentRegistrationServiceImpl(
                captchaService,
                emailCodeService,
                passwordService,
                userMapper,
                roleMapper,
                userRoleMapper,
                studentProfileMapper,
                CLOCK);
        lenient().when(passwordService.encode("StrongPass#2026")).thenReturn("bcrypt-hash");
        lenient().when(userMapper.insert(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(20L);
            return 1;
        });
        SysRole studentRole = new SysRole();
        studentRole.setId(2L);
        studentRole.setRoleCode("STUDENT");
        lenient().when(roleMapper.findEnabledByRoleCode("STUDENT")).thenReturn(studentRole);
    }

    @Test
    void studentRegistrationSucceedsAndAssignsOnlyStudentRole() {
        RegisterResultView result = service.register(command());

        assertEquals(20L, result.userId());
        assertEquals(List.of("STUDENT"), result.roles());
        verify(captchaService).verify(
                "captcha-id",
                com.campus.jobagent.modules.auth.enums.CaptchaScene.REGISTER,
                "7");
        verify(emailCodeService).verify(
                "student@example.com",
                EmailCodePurpose.REGISTER,
                "123456");

        ArgumentCaptor<SysUserRole> roleCaptor =
                ArgumentCaptor.forClass(SysUserRole.class);
        verify(userRoleMapper).insert(roleCaptor.capture());
        assertEquals(2L, roleCaptor.getValue().getRoleId());

        ArgumentCaptor<SysUser> userCaptor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(userCaptor.capture());
        assertEquals("bcrypt-hash", userCaptor.getValue().getPasswordHash());
        assertEquals(1, userCaptor.getValue().getStatus());
        verify(studentProfileMapper).insert(any(StudentProfile.class));
    }

    @Test
    void registrationCommandHasNoClientControlledRoleFields() {
        assertThrows(NoSuchFieldException.class,
                () -> RegisterCommand.class.getDeclaredField("roleCode"));
        assertThrows(NoSuchFieldException.class,
                () -> RegisterCommand.class.getDeclaredField("roleId"));
    }

    @Test
    void duplicateEmailFailsBeforeInsert() {
        when(userMapper.countByEmail("student@example.com")).thenReturn(1);

        assertThrows(BizException.class, () -> service.register(command()));
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void emailCodePurposeMismatchFailsRegistration() {
        doThrow(new BizException(
                com.campus.jobagent.common.api.ResultCode.PARAM_INVALID,
                "邮箱验证码用途不匹配"))
                .when(emailCodeService)
                .verify(eq("student@example.com"),
                        eq(EmailCodePurpose.REGISTER),
                        anyString());

        assertThrows(BizException.class, () -> service.register(command()));
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void consumedEmailCodeCannotBeUsedForSecondRegistration() {
        doNothing()
                .doThrow(new BizException(
                        com.campus.jobagent.common.api.ResultCode.CONFLICT,
                        "邮箱验证码无效、已过期或已使用"))
                .when(emailCodeService)
                .verify(eq("student@example.com"),
                        eq(EmailCodePurpose.REGISTER),
                        anyString());

        service.register(command());

        assertThrows(BizException.class, () -> service.register(command()));
    }

    private RegisterCommand command() {
        return new RegisterCommand(
                "student01",
                "StrongPass#2026",
                "张同学",
                "student@example.com",
                "123456",
                "captcha-id",
                "7",
                "13800000000",
                "20240001",
                3L,
                "本科",
                2028,
                "Java",
                "后端开发",
                "127.0.0.1",
                "test-agent");
    }
}
