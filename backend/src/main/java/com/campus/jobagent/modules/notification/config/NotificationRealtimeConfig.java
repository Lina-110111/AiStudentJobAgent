/*
 * 【实时通信与消息队列模块】WebSocket 端点与 Kafka 错误处理配置
 * 功能：注册实时通知的 WebSocket 端点，并声明 Kafka 消费端的重试与死信策略。
 * 逻辑：把 handler 与握手拦截器挂到 /ws/notifications 并按配置放开跨域；Kafka 消费失败按 1s 起、2 倍增长、上限 30s 退避重试 5 次，仍失败则投递到 <topic>.DLT，避免坏消息堵住分区。
 */
package com.campus.jobagent.modules.notification.config;

import com.campus.jobagent.modules.notification.websocket.NotificationWebSocketHandler;
import com.campus.jobagent.modules.notification.websocket.NotificationWebSocketHandshakeInterceptor;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;

@Configuration
@EnableWebSocket
public class NotificationRealtimeConfig implements WebSocketConfigurer {

    private final NotificationWebSocketHandler handler;
    private final NotificationWebSocketHandshakeInterceptor handshakeInterceptor;
    private final String allowedOrigins;

    public NotificationRealtimeConfig(
            NotificationWebSocketHandler handler,
            NotificationWebSocketHandshakeInterceptor handshakeInterceptor,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
        this.handler = handler;
        this.handshakeInterceptor = handshakeInterceptor;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String[] origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toArray(String[]::new);
        registry.addHandler(handler, "/ws/notifications")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns(origins);
    }

    @Bean
    public DefaultErrorHandler notificationKafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, exception) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(5);
        backOff.setInitialInterval(1000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(30000L);
        return new DefaultErrorHandler(recoverer, backOff);
    }
}
