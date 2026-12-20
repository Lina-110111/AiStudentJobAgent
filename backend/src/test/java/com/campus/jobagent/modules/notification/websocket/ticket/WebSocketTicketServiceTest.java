package com.campus.jobagent.modules.notification.websocket.ticket;

import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.security.AuthenticatedLoginSession;
import com.campus.jobagent.security.JwtTokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebSocketTicketServiceTest {

    private static final String SECRET =
            "01234567890123456789012345678901";
    private static final String ISSUER = "test-issuer";
    private static final String HMAC_SECRET =
            "test-hmac-secret-with-at-least-32-bytes-123456";
    private static final String ACCESS_JTI_HASH = "a".repeat(64);
    private static final AuthenticatedLoginSession NOTIFICATION_SESSION =
            new AuthenticatedLoginSession(
                    11L,
                    7L,
                    "student",
                    ACCESS_JTI_HASH,
                    "STUDENT",
                    List.of("STUDENT"),
                    List.of("api.notification.use"));

    private JwtTokenProvider provider;
    private HmacSha256Service hmac;
    private InMemoryStore store;
    private WebSocketTicketService service;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider(SECRET, 720, ISSUER);
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(HMAC_SECRET);
        hmac = new HmacSha256Service(properties);
        store = new InMemoryStore();
        service = new WebSocketTicketService(provider, hmac, store);
    }

    @Test
    void issuedTicketIsBoundToSessionAndCanOnlyBeConsumedOnce() {
        String rawTicket = issue(NOTIFICATION_SESSION, WebSocketTicketPurpose.NOTIFICATION);
        String ticketId = provider.parseWebSocketTicket(rawTicket).ticketId();

        String storedValue = store.records.get(hmac.hash(ticketId)).encode();
        assertFalse(storedValue.contains(rawTicket));

        WebSocketTicketRecord record = service.consume(rawTicket);
        assertEquals(7L, record.userId());
        assertEquals(11L, record.sessionId());
        assertEquals(ACCESS_JTI_HASH, record.jtiHash());
        assertEquals(WebSocketTicketPurpose.NOTIFICATION, record.purpose());

        assertThrows(IllegalArgumentException.class, () -> service.consume(rawTicket));
    }

    @Test
    void concurrentConsumptionHasAtMostOneWinner() throws Exception {
        String rawTicket = issue(NOTIFICATION_SESSION, WebSocketTicketPurpose.NOTIFICATION);
        int requests = 24;
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        try {
            for (int index = 0; index < requests; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        service.consume(rawTicket);
                        return true;
                    } catch (IllegalArgumentException exception) {
                        return false;
                    }
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int winners = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(5, TimeUnit.SECONDS)) {
                    winners++;
                }
            }
            assertEquals(1, winners);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void forgedUnknownPurposeAndRecordMismatchAreRejected() {
        String accessToken = provider.generateTokenWithJti(
                7L,
                "student",
                List.of("STUDENT"),
                "access-jti");
        assertThrows(RuntimeException.class, () -> service.consume(accessToken));

        JwtTokenProvider.IssuedWebSocketTicket unknownPurpose =
                provider.generateWebSocketTicket("unknown-purpose-id", "OTHER");
        assertThrows(IllegalArgumentException.class,
                () -> service.consume(unknownPurpose.token()));

        String notificationTicket =
                issue(NOTIFICATION_SESSION, WebSocketTicketPurpose.NOTIFICATION);
        var claims = provider.parseWebSocketTicket(notificationTicket);
        String ticketHash = hmac.hash(claims.ticketId());
        WebSocketTicketRecord original = store.records.get(ticketHash);
        store.records.put(ticketHash, new WebSocketTicketRecord(
                original.ticketIdHash(),
                original.sessionId(),
                original.userId(),
                original.jtiHash(),
                WebSocketTicketPurpose.DASHBOARD,
                original.expiresAtEpochSecond()));
        assertThrows(IllegalArgumentException.class,
                () -> service.consume(notificationTicket));
        assertFalse(store.records.containsKey(ticketHash));
    }

    @Test
    void expiredTicketIsRejectedBeforeConsumption() {
        Instant now = Instant.now();
        String expired = Jwts.builder()
                .issuer(ISSUER)
                .claim("tokenUse", "WEBSOCKET")
                .claim("ticketPurpose", "NOTIFICATION")
                .id("expired-ticket")
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(1)))
                .signWith(
                        Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)),
                        Jwts.SIG.HS256)
                .compact();

        assertThrows(RuntimeException.class, () -> service.consume(expired));
        assertTrue(store.records.isEmpty());
    }

    @Test
    void storageFailureRejectsIssuanceAndConsumption() {
        String issuedBeforeOutage =
                issue(NOTIFICATION_SESSION, WebSocketTicketPurpose.NOTIFICATION);
        store.unavailable = true;

        assertThrows(WebSocketTicketUnavailableException.class,
                () -> issue(
                        NOTIFICATION_SESSION,
                        WebSocketTicketPurpose.NOTIFICATION));
        assertThrows(WebSocketTicketUnavailableException.class,
                () -> service.consume(issuedBeforeOutage));
    }

    @Test
    void issuanceRequiresCurrentPurposePermission() {
        AuthenticatedLoginSession withoutPermission =
                new AuthenticatedLoginSession(
                        12L,
                        7L,
                        "student",
                        ACCESS_JTI_HASH,
                        "STUDENT",
                        List.of("STUDENT"),
                        List.of());

        assertThrows(AccessDeniedException.class,
                () -> issue(withoutPermission, WebSocketTicketPurpose.NOTIFICATION));
        assertTrue(store.records.isEmpty());
    }

    private String issue(
            AuthenticatedLoginSession session,
            WebSocketTicketPurpose purpose) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(session.userId(), null, List.of());
        authentication.setDetails(session);
        return service.issue(authentication, purpose).ticket();
    }

    private static final class InMemoryStore implements WebSocketTicketStore {
        private final ConcurrentHashMap<String, WebSocketTicketRecord> records =
                new ConcurrentHashMap<>();
        private volatile boolean unavailable;

        @Override
        public boolean save(
                String ticketIdHash,
                WebSocketTicketRecord record,
                Duration ttl) {
            if (unavailable) {
                throw unavailable();
            }
            return records.putIfAbsent(ticketIdHash, record) == null;
        }

        @Override
        public Optional<WebSocketTicketRecord> consume(String ticketIdHash) {
            if (unavailable) {
                throw unavailable();
            }
            return Optional.ofNullable(records.remove(ticketIdHash));
        }

        private WebSocketTicketUnavailableException unavailable() {
            return new WebSocketTicketUnavailableException(
                    "test ticket store unavailable",
                    null);
        }
    }
}
