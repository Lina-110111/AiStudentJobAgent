/*
 * 【实时通信与消息队列模块】WebSocket 握手集成测试
 * 功能：用真实握手验证票据鉴权与消息收发。
 * 逻辑：包含：带票据的握手可以收到 CONNECTED、完成 PING/PONG 与客户端 ACK；直接用长有效期访问令牌握手会被拒绝并返回 401。
 */
package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.config.NotificationRealtimeConfig;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.security.JwtPrincipal;
import com.campus.jobagent.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

/** 独立 Tomcat 与 Java WebSocket 客户端验证真实 HTTP Upgrade，而非 HTTP 200 或 mock 协议。 */
@SpringBootTest(
        classes = {
                NotificationWebSocketIntegrationTest.TestApplication.class,
                NotificationRealtimeConfig.class,
                NotificationWebSocketHandler.class,
                NotificationWebSocketHandshakeInterceptor.class,
                NotificationWebSocketRegistry.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NotificationWebSocketIntegrationTest {

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(7L, "student", "STUDENT", List.of("STUDENT"), "access-jti");

    @LocalServerPort
    private int port;
    @Autowired
    private JwtTokenProvider tokenProvider;
    @Autowired
    private NotificationService notificationService;

    @BeforeEach
    void resetService() {
        reset(notificationService);
    }

    @Test
    void realUpgradeSupportsConnectedPingPongAndClientAcknowledgement() throws Exception {
        String ticket = tokenProvider.generateWebSocketTicket(STUDENT);
        MessageListener listener = new MessageListener();
        WebSocket webSocket = open(ticket, listener).join();
        try {
            assertTrue(listener.connected.await(5, TimeUnit.SECONDS),
                    () -> "未收到 CONNECTED，实际消息=" + listener.messages);

            webSocket.sendText("{\"type\":\"PING\",\"clientTimestamp\":12345}", true).join();
            assertTrue(listener.pong.await(5, TimeUnit.SECONDS),
                    () -> "未收到 PONG，实际消息=" + listener.messages);
            assertTrue(listener.messages.stream().anyMatch(payload ->
                    payload.contains("PONG") && payload.contains("12345")));

            webSocket.sendText("{\"type\":\"ACK\",\"eventId\":\"event-it\"}", true).join();
            assertTrue(listener.ack.await(5, TimeUnit.SECONDS),
                    () -> "未收到 ACK_OK，实际消息=" + listener.messages);
            verify(notificationService).acknowledge("event-it", 7L);
        } finally {
            if (!webSocket.isOutputClosed()) {
                webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "test-complete").join();
            }
        }
    }

    @Test
    void longLivedAccessTokenReceivesRealHandshake401() {
        String accessToken = tokenProvider.generateTokenWithJti(
                7L, "student", List.of("STUDENT"), "access-jti");
        CompletionException exception = assertThrows(CompletionException.class,
                () -> open(accessToken, new MessageListener()).join());
        WebSocketHandshakeException handshakeException =
                assertInstanceOf(WebSocketHandshakeException.class, exception.getCause());
        assertEquals(401, handshakeException.getResponse().statusCode());
    }

    private CompletableFuture<WebSocket> open(String ticket, MessageListener listener) {
        String encoded = URLEncoder.encode(ticket, StandardCharsets.UTF_8);
        URI uri = URI.create("ws://localhost:" + port + "/ws/notifications?ticket=" + encoded);
        return HttpClient.newHttpClient().newWebSocketBuilder()
                .header("Origin", "http://localhost:5173")
                .buildAsync(uri, listener)
                .orTimeout(5, TimeUnit.SECONDS);
    }

    private static final class MessageListener implements WebSocket.Listener {
        private final List<String> messages = new CopyOnWriteArrayList<>();
        private final CountDownLatch connected = new CountDownLatch(1);
        private final CountDownLatch pong = new CountDownLatch(1);
        private final CountDownLatch ack = new CountDownLatch(1);
        private final StringBuilder frame = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            frame.append(data);
            if (last) {
                String payload = frame.toString();
                frame.setLength(0);
                messages.add(payload);
                if (payload.contains("CONNECTED")) connected.countDown();
                if (payload.contains("PONG")) pong.countDown();
                if (payload.contains("ACK_OK")) ack.countDown();
            }
            webSocket.request(1);
            return null;
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            SecurityAutoConfiguration.class,
            SecurityFilterAutoConfiguration.class,
            UserDetailsServiceAutoConfiguration.class
    })
    static class TestApplication {

        @Bean
        JwtTokenProvider jwtTokenProvider() {
            return new JwtTokenProvider("01234567890123456789012345678901", 720, "test-issuer");
        }

        @Bean
        NotificationService notificationService() {
            return mock(NotificationService.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().registerModule(new JavaTimeModule());
        }

        @Bean
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate() {
            return mock(KafkaTemplate.class);
        }
    }
}
