package com.campus.jobagent.modules.policy.service.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * OpenAI 兼容的大模型客户端。
 *
 * <p>密钥只从环境变量读取，未配置时直接返回空结果，由上层使用规则抽取回答，
 * 保证项目在无外部模型的情况下仍可运行。</p>
 */
@Component
public class AiChatClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiChatClient.class);

    private final String baseUrl;

    private final String apiKey;

    private final String model;

    private final Duration timeout;

    private final HttpClient httpClient;

    private final ObjectMapper objectMapper;

    public AiChatClient(
            @Value("${AI_BASE_URL:}") String baseUrl,
            @Value("${AI_API_KEY:}") String apiKey,
            @Value("${AI_MODEL:deepseek-chat}") String model,
            @Value("${AI_TIMEOUT_SECONDS:20}") long timeoutSeconds,
            ObjectMapper objectMapper) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = StringUtils.hasText(model) ? model.trim() : "deepseek-chat";
        this.timeout = Duration.ofSeconds(timeoutSeconds <= 0 ? 20 : timeoutSeconds);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return StringUtils.hasText(baseUrl) && StringUtils.hasText(apiKey);
    }

    public String modelName() {
        return model;
    }

    public Optional<String> chat(List<Map<String, String>> messages) {
        if (!isConfigured() || messages == null || messages.isEmpty()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("messages", messages);
            payload.put("temperature", 0.2);
            payload.put("max_tokens", 900);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint()))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOGGER.warn("大模型调用失败: status={}", response.statusCode());
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content")
                    .asText("");
            return StringUtils.hasText(content) ? Optional.of(content.trim()) : Optional.empty();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("大模型调用被中断");
            return Optional.empty();
        } catch (Exception exception) {
            LOGGER.warn("大模型调用异常: {}", exception.getMessage());
            return Optional.empty();
        }
    }

    private String endpoint() {
        String normalized = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        return normalized.endsWith("/chat/completions")
                ? normalized
                : normalized + "/chat/completions";
    }
}
