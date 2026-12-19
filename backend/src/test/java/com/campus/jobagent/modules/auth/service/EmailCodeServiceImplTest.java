package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.common.redis.auth.EmailCodeCredential;
import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.entity.AuthEmailCode;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.mail.EmailCodeMessage;
import com.campus.jobagent.modules.auth.mail.EmailCodeSender;
import com.campus.jobagent.modules.auth.mapper.AuthEmailCodeMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.EmailCodeIssueResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailCodeServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));
    private static final String EMAIL = "student@example.com";

    @Mock
    private AuthEmailCodeMapper emailCodeMapper;

    @Mock
    private EmailCodeSender emailCodeSender;

    @Mock
    private RedisCacheService cacheService;

    private HmacSha256Service hmacService;
    private EmailCodeServiceImpl emailCodeService;

    @BeforeEach
    void setUp() {
        hmacService = new HmacSha256Service(properties());
        emailCodeService = new EmailCodeServiceImpl(
                emailCodeMapper, hmacService, emailCodeSender, cacheService, CLOCK);
    }

    @Test
    void issuesSixDigitCodeAndPersistsOnlyHash() {
        AtomicReference<EmailCodeMessage> sentMessage = new AtomicReference<>();
        when(emailCodeMapper.findLatestByEmailAndPurpose(anyString(), anyString()))
                .thenReturn(null);
        when(emailCodeMapper.countSentByEmailSince(anyString(), anyString(), any()))
                .thenReturn(0);
        when(emailCodeMapper.countSentByRequesterIpSince(anyString(), any()))
                .thenReturn(0);
        when(emailCodeMapper.insert(any(AuthEmailCode.class))).thenAnswer(invocation -> {
            AuthEmailCode entity = invocation.getArgument(0);
            entity.setId(1L);
            return 1;
        });
        doAnswer(invocation -> {
            sentMessage.set(invocation.getArgument(0));
            return null;
        }).when(emailCodeSender).send(any(EmailCodeMessage.class));

        EmailCodeIssueResult result = emailCodeService.issue(
                EMAIL, null, EmailCodePurpose.REGISTER, "127.0.0.1");

        assertTrue(sentMessage.get().code().matches("\\d{6}"));
        assertFalse(result.toString().contains(sentMessage.get().code()));
        assertFalse(sentMessage.get().toString().contains(sentMessage.get().code()));
        assertEquals(300, java.time.Duration.between(
                LocalDateTime.now(CLOCK), result.expiresAt()).toSeconds());
        verify(cacheService).put(anyString(), any(EmailCodeCredential.class), any(Duration.class));
    }

    @Test
    void expiredEmailCodeCannotBeUsed() {
        AuthEmailCode entity = entity("123456", EmailCodePurpose.REGISTER);
        entity.setExpiresAt(LocalDateTime.now(CLOCK).minusSeconds(1));
        when(emailCodeMapper.findLatestUsable(anyString(), anyString()))
                .thenReturn(entity);

        assertThrows(BizException.class, () -> emailCodeService.verify(
                EMAIL, EmailCodePurpose.REGISTER, "123456"));
        verify(emailCodeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void emailCodeAtAttemptLimitCannotBeUsed() {
        AuthEmailCode entity = entity("123456", EmailCodePurpose.REGISTER);
        entity.setAttemptCount(5);
        when(emailCodeMapper.findLatestUsable(anyString(), anyString()))
                .thenReturn(entity);

        assertThrows(BizException.class, () -> emailCodeService.verify(
                EMAIL, EmailCodePurpose.REGISTER, "123456"));
        verify(emailCodeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void emailCodePurposeMustMatch() {
        AuthEmailCode entity = entity("123456", EmailCodePurpose.PASSWORD_RESET);
        when(emailCodeMapper.findLatestUsable(anyString(), anyString()))
                .thenReturn(entity);

        assertThrows(BizException.class, () -> emailCodeService.verify(
                EMAIL, EmailCodePurpose.REGISTER, "123456"));
        verify(emailCodeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void successfulEmailCodeCannotBeUsedTwice() {
        AuthEmailCode entity = entity("123456", EmailCodePurpose.REGISTER);
        when(emailCodeMapper.findLatestUsable(anyString(), anyString()))
                .thenReturn(entity)
                .thenReturn(null);
        when(emailCodeMapper.recordAttempt(entity.getId(), true)).thenReturn(1);

        emailCodeService.verify(EMAIL, EmailCodePurpose.REGISTER, "123456");

        assertThrows(BizException.class, () -> emailCodeService.verify(
                EMAIL, EmailCodePurpose.REGISTER, "123456"));
    }

    @Test
    void enforcesSixtySecondResendInterval() {
        AuthEmailCode latest = entity("123456", EmailCodePurpose.REGISTER);
        latest.setSentAt(LocalDateTime.now(CLOCK).minusSeconds(30));
        when(emailCodeMapper.findLatestByEmailAndPurpose(anyString(), anyString()))
                .thenReturn(latest);

        assertThrows(BizException.class, () -> emailCodeService.issue(
                EMAIL, null, EmailCodePurpose.REGISTER, "127.0.0.1"));
        verify(emailCodeSender, never()).send(any(EmailCodeMessage.class));
    }

    @Test
    void redisHitVerifiesCorrectCodeAndEvictsKey() {
        EmailCodeCredential cred = redisCredential("123456", EmailCodePurpose.REGISTER);
        when(cacheService.get(anyString(), eq(EmailCodeCredential.class))).thenReturn(cred);

        emailCodeService.verify(EMAIL, EmailCodePurpose.REGISTER, "123456");

        verify(cacheService).evict(anyString());
        verify(emailCodeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void redisHitWrongCodeWritesBackAttempt() {
        EmailCodeCredential cred = redisCredential("123456", EmailCodePurpose.REGISTER);
        when(cacheService.get(anyString(), eq(EmailCodeCredential.class))).thenReturn(cred);

        assertThrows(BizException.class,
                () -> emailCodeService.verify(EMAIL, EmailCodePurpose.REGISTER, "000000"));

        verify(cacheService).put(anyString(), eq(cred), any(Duration.class));
        verify(emailCodeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    private EmailCodeCredential redisCredential(String code, EmailCodePurpose purpose) {
        long sentAt = LocalDateTime.now(CLOCK).minusSeconds(10)
                .atZone(CLOCK.getZone()).toInstant().toEpochMilli();
        long expiresAt = LocalDateTime.now(CLOCK).plusMinutes(5)
                .atZone(CLOCK.getZone()).toInstant().toEpochMilli();
        return new EmailCodeCredential(hmacService.hash(EMAIL), null, purpose.name(),
                hmacService.hash(code), 0, 5, sentAt, expiresAt, false);
    }

    private AuthEmailCode entity(String code, EmailCodePurpose purpose) {
        AuthEmailCode entity = new AuthEmailCode();
        entity.setId(1L);
        entity.setEmailHash(hmacService.hash(EMAIL));
        entity.setPurpose(purpose.name());
        entity.setCodeHash(hmacService.hash(code));
        entity.setAttemptCount(0);
        entity.setMaxAttempts(5);
        entity.setSentAt(LocalDateTime.now(CLOCK).minusSeconds(10));
        entity.setExpiresAt(LocalDateTime.now(CLOCK).plusMinutes(5));
        entity.setCreatedAt(LocalDateTime.now(CLOCK).minusSeconds(10));
        return entity;
    }

    private AuthSecurityProperties properties() {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(
                "test-hmac-secret-with-at-least-32-bytes-123456");
        return properties;
    }
}
