package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.common.redis.auth.CaptchaCredential;
import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.entity.AuthCaptchaChallenge;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.CaptchaType;
import com.campus.jobagent.modules.auth.mapper.AuthCaptchaChallengeMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.CaptchaChallengeView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaptchaServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));

    @Mock
    private AuthCaptchaChallengeMapper challengeMapper;

    @Mock
    private RedisCacheService cacheService;

    private HmacSha256Service hmacService;
    private CaptchaServiceImpl captchaService;

    @BeforeEach
    void setUp() {
        hmacService = new HmacSha256Service(properties());
        captchaService = new CaptchaServiceImpl(challengeMapper, hmacService, cacheService, CLOCK);
    }

    @Test
    void storesOnlyAnswerHashWhenCreatingChallenge() {
        captchaService.createChallenge(
                CaptchaScene.LOGIN, CaptchaType.MATH, "127.0.0.1");

        ArgumentCaptor<AuthCaptchaChallenge> captor =
                ArgumentCaptor.forClass(AuthCaptchaChallenge.class);
        verify(challengeMapper).insert(captor.capture());
        AuthCaptchaChallenge stored = captor.getValue();

        assertNotNull(stored.getChallengeId());
        assertEquals(64, stored.getAnswerHash().length());
        assertFalse(stored.getAnswerHash().contains(" = ?"));
        assertEquals(3, java.time.Duration.between(
                LocalDateTime.now(CLOCK), stored.getExpiresAt()).toMinutes());
        verify(cacheService).put(anyString(), any(CaptchaCredential.class), any(Duration.class));
    }

    @Test
    void expiredChallengeCannotBeUsed() {
        AuthCaptchaChallenge challenge = challenge(
                "expired", CaptchaScene.LOGIN, "7",
                LocalDateTime.now(CLOCK).minusSeconds(1));
        when(challengeMapper.findUsableByChallengeId("expired")).thenReturn(challenge);

        assertThrows(BizException.class,
                () -> captchaService.verify("expired", CaptchaScene.LOGIN, "7"));
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void successfulChallengeCannotBeUsedTwice() {
        AuthCaptchaChallenge challenge = challenge(
                "one-time", CaptchaScene.LOGIN, "7",
                LocalDateTime.now(CLOCK).plusMinutes(1));
        when(challengeMapper.findUsableByChallengeId("one-time"))
                .thenReturn(challenge)
                .thenReturn(null);
        when(challengeMapper.recordAttempt(challenge.getId(), true)).thenReturn(1);

        captchaService.verify("one-time", CaptchaScene.LOGIN, "7");

        assertThrows(BizException.class,
                () -> captchaService.verify("one-time", CaptchaScene.LOGIN, "7"));
    }

    @Test
    void rejectsChallengeUsedInDifferentScene() {
        AuthCaptchaChallenge challenge = challenge(
                "scene", CaptchaScene.REGISTER, "7",
                LocalDateTime.now(CLOCK).plusMinutes(1));
        when(challengeMapper.findUsableByChallengeId("scene")).thenReturn(challenge);

        assertThrows(BizException.class,
                () -> captchaService.verify("scene", CaptchaScene.LOGIN, "7"));
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void wrongAnswerAtAttemptLimitIsConsumed() {
        AuthCaptchaChallenge challenge = challenge(
                "attempt-limit", CaptchaScene.LOGIN, "7",
                LocalDateTime.now(CLOCK).plusMinutes(1));
        challenge.setAttemptCount(4);
        when(challengeMapper.findUsableByChallengeId("attempt-limit"))
                .thenReturn(challenge);
        when(challengeMapper.recordAttempt(challenge.getId(), false)).thenReturn(1);

        assertThrows(BizException.class,
                () -> captchaService.verify(
                        "attempt-limit", CaptchaScene.LOGIN, "8"));
        verify(challengeMapper).recordAttempt(challenge.getId(), false);
    }

    @Test
    void createsSequenceChallengeWithoutReturningAnswer() {
        CaptchaChallengeView view = captchaService.createChallenge(
                CaptchaScene.REGISTER, CaptchaType.SEQUENCE, "127.0.0.1");

        assertEquals(CaptchaType.SEQUENCE, view.challengeType());
        assertEquals(6, view.options().size());
        assertFalse(view.prompt().contains(","));
        verify(challengeMapper).insert(any(AuthCaptchaChallenge.class));
    }

    @Test
    void redisHitVerifiesCorrectAnswerAndEvictsKey() {
        CaptchaCredential cred = redisCredential("redis-ok", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);

        captchaService.verify("redis-ok", CaptchaScene.LOGIN, "7");

        verify(cacheService).evict(anyString());
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    @Test
    void redisHitWrongAnswerWritesBackAttempt() {
        CaptchaCredential cred = redisCredential("redis-wrong", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);

        assertThrows(BizException.class,
                () -> captchaService.verify("redis-wrong", CaptchaScene.LOGIN, "8"));

        verify(cacheService).put(anyString(), eq(cred), any(Duration.class));
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
    }

    private CaptchaCredential redisCredential(
            String challengeId, CaptchaScene scene, String answer) {
        long expiresAt = LocalDateTime.now(CLOCK).plusMinutes(3)
                .atZone(CLOCK.getZone()).toInstant().toEpochMilli();
        return new CaptchaCredential(challengeId, CaptchaType.MATH.name(), scene.name(),
                hmacService.hash(answer), 0, 5, expiresAt, false);
    }

    private AuthCaptchaChallenge challenge(
            String challengeId,
            CaptchaScene scene,
            String answer,
            LocalDateTime expiresAt) {
        AuthCaptchaChallenge challenge = new AuthCaptchaChallenge();
        challenge.setId(1L);
        challenge.setChallengeId(challengeId);
        challenge.setChallengeType(CaptchaType.MATH.name());
        challenge.setScene(scene.name());
        challenge.setAnswerHash(hmacService.hash(answer));
        challenge.setAttemptCount(0);
        challenge.setMaxAttempts(5);
        challenge.setExpiresAt(expiresAt);
        challenge.setCreatedAt(LocalDateTime.now(CLOCK));
        return challenge;
    }

    private AuthSecurityProperties properties() {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(
                "test-hmac-secret-with-at-least-32-bytes-123456");
        return properties;
    }
}
