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
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
        verify(challengeMapper, times(1)).recordAttempt(challenge.getId(), true);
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
    void redisHitVerifiesCorrectAnswerConsumesDatabaseAndEvictsKey() {
        CaptchaCredential cred = redisCredential("redis-ok", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        when(challengeMapper.recordAttemptByChallengeId("redis-ok", true)).thenReturn(1);

        captchaService.verify("redis-ok", CaptchaScene.LOGIN, "7");

        verify(cacheService).evict(anyString());
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
        verify(challengeMapper).recordAttemptByChallengeId("redis-ok", true);
    }

    @Test
    void redisHitWrongAnswerRecordsFailedAttemptAndEvictsKey() {
        CaptchaCredential cred = redisCredential("redis-wrong", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        when(challengeMapper.recordAttemptByChallengeId("redis-wrong", false)).thenReturn(1);

        assertThrows(BizException.class,
                () -> captchaService.verify("redis-wrong", CaptchaScene.LOGIN, "8"));

        verify(challengeMapper).recordAttemptByChallengeId("redis-wrong", false);
        verify(challengeMapper, never()).recordAttemptByChallengeId("redis-wrong", true);
        verify(challengeMapper, never()).recordAttempt(any(), anyBoolean());
        verify(cacheService).evict(anyString());
        verify(cacheService, never()).put(anyString(), any(), any(Duration.class));
    }

    @Test
    void redisKeyDeletedFallsBackToDatabaseCannotReplay() {
        AuthCaptchaChallenge challenge = challenge(
                "fallback-once", CaptchaScene.LOGIN, "7",
                LocalDateTime.now(CLOCK).plusMinutes(1));
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(null);
        when(challengeMapper.findUsableByChallengeId("fallback-once"))
                .thenReturn(challenge)
                .thenReturn(null);
        when(challengeMapper.recordAttempt(challenge.getId(), true)).thenReturn(1);

        captchaService.verify("fallback-once", CaptchaScene.LOGIN, "7");
        assertThrows(BizException.class,
                () -> captchaService.verify("fallback-once", CaptchaScene.LOGIN, "7"));

        verify(challengeMapper, times(1)).recordAttempt(challenge.getId(), true);
        verify(challengeMapper, never()).recordAttemptByChallengeId(anyString(), anyBoolean());
    }

    @Test
    void redisHitRejectsWhenAtomicDatabaseConsumptionLosesRace() {
        CaptchaCredential cred = redisCredential("redis-lost-race", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        when(challengeMapper.recordAttemptByChallengeId("redis-lost-race", true)).thenReturn(0);

        assertThrows(BizException.class,
                () -> captchaService.verify("redis-lost-race", CaptchaScene.LOGIN, "7"));

        verify(cacheService).evict(anyString());
    }

    @Test
    void redisHitDoesNotReturnSuccessWhenDatabaseUpdateThrows() {
        CaptchaCredential cred = redisCredential("redis-db-down", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        when(challengeMapper.recordAttemptByChallengeId("redis-db-down", true))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));

        assertThrows(DataAccessResourceFailureException.class,
                () -> captchaService.verify("redis-db-down", CaptchaScene.LOGIN, "7"));

        verify(cacheService, never()).evict(anyString());
    }

    @Test
    void redisHitDefersEvictionUntilTransactionCommit() {
        CaptchaCredential cred = redisCredential("redis-tx", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        when(challengeMapper.recordAttemptByChallengeId("redis-tx", true)).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        try {
            captchaService.verify("redis-tx", CaptchaScene.LOGIN, "7");

            verify(cacheService, never()).evict(anyString());
            assertFalse(TransactionSynchronizationManager.getSynchronizations().isEmpty());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(cacheService).evict(anyString());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void expiredRedisCredentialIsRejectedWithoutDatabaseUpdateOrEviction() {
        long expiredAt = LocalDateTime.now(CLOCK).minusSeconds(1)
                .atZone(CLOCK.getZone()).toInstant().toEpochMilli();
        CaptchaCredential cred = new CaptchaCredential(
                "redis-expired", CaptchaType.MATH.name(), CaptchaScene.LOGIN.name(),
                hmacService.hash("7"), 0, 5, expiredAt, false);
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);

        assertThrows(BizException.class,
                () -> captchaService.verify("redis-expired", CaptchaScene.LOGIN, "7"));

        verifyNoInteractions(challengeMapper);
        verify(cacheService, never()).evict(anyString());
    }

    @Test
    void concurrentRedisRequestsCanConsumeChallengeOnlyOnce() throws Exception {
        CaptchaCredential cred = redisCredential("redis-concurrent", CaptchaScene.LOGIN, "7");
        when(cacheService.get(anyString(), eq(CaptchaCredential.class))).thenReturn(cred);
        AtomicInteger rowResults = new AtomicInteger();
        when(challengeMapper.recordAttemptByChallengeId("redis-concurrent", true))
                .thenAnswer(invocation -> rowResults.getAndIncrement() == 0 ? 1 : 0);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> first = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    captchaService.verify("redis-concurrent", CaptchaScene.LOGIN, "7");
                    return true;
                } catch (BizException exception) {
                    return false;
                }
            });
            Future<Boolean> second = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    captchaService.verify("redis-concurrent", CaptchaScene.LOGIN, "7");
                    return true;
                } catch (BizException exception) {
                    return false;
                }
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int successes = (first.get(5, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(5, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successes);
            verify(challengeMapper, times(2))
                    .recordAttemptByChallengeId("redis-concurrent", true);
        } finally {
            executor.shutdownNow();
        }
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
