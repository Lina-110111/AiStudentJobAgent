package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserQueryServiceImplTest {

    @Mock
    private SysUserMapper userMapper;

    private UserQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserQueryServiceImpl(userMapper);
    }

    @Test
    void returnsPublicAccountViewWithoutPasswordHash() {
        SysUser user = user();
        when(userMapper.selectById(1L)).thenReturn(user);

        UserAccountView view = service.findById(1L).orElseThrow();

        assertEquals(1L, view.userId());
        assertEquals("student01", view.username());
        assertEquals("student@example.com", view.email());
        assertTrue(view.mustChangePassword());
        assertFalse(view.toString().contains("password-hash"));
    }

    @Test
    void normalizesEmailBeforeLookup() {
        when(userMapper.findByEmail("student@example.com")).thenReturn(user());

        assertTrue(service.findByEmail("  STUDENT@example.com ").isPresent());
        verify(userMapper).findByEmail("student@example.com");
    }

    @Test
    void invalidIdDoesNotQueryDatabase() {
        assertTrue(service.findById(0L).isEmpty());
        verify(userMapper, never()).selectById(0L);
    }

    private SysUser user() {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("student01");
        user.setPasswordHash("password-hash");
        user.setRealName("张同学");
        user.setEmail("student@example.com");
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setStatus(1);
        user.setMustChangePassword(1);
        return user;
    }
}
