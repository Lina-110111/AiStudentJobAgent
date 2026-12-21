/*
 * 【AI 面试训练模块】大模型评分客户端
 * 功能：调用 OpenAI 兼容的 /chat/completions 接口，用固定提示词要求模型只输出 JSON 评分。
 * 逻辑：未配置 api-key、请求超时或返回无法解析时返回 Optional.empty，由 InterviewEvaluator 降级到规则评分，保证接口不因外部依赖不可用而失败。
 */
package com.campus.jobagent.modules.interview.service;

import com.campus.jobagent.modules.interview.enums.EvaluationSourceType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 大模型评分客户端。未配置 api-key 时返回空结果，由规则评分兜底。
 * 配置项（写在环境变量或本地配置中，禁止提交到仓库）：
 * app.ai.enabled、app.ai.base-url、app.ai.api-key、app.ai.model、app.ai.timeout-ms。
 * 为与政策问答模块共用同一套模型配置，未设置 app.ai.* 时回落到 AI_BASE_URL、AI_API_KEY、AI_MODEL。
 */
@Component
public class InterviewAiClient {

    private static final Logger log = LoggerFactory.getLogger(InterviewAiClient.class);

    private static final String SYSTEM_PROMPT = """
            你是一名严谨的校园招聘面试官。请根据面试问题与学生回答给出评分。
            只输出 JSON，不要输出任何解释性文字，格式如下：
            {"logicScore":75,"completenessScore":70,"expressionScore":80,
             "evaluation":"评价理由","suggestions":["建议1","建议2"]}
            三个分数取值范围均为 0 到 100 的数字。
            """;

    private final ObjectMapper objectMapper;

    private final RestClient restClient;

    private final String model;

    public InterviewAiClient(ObjectMapper objectMapper,
                             @Value("${app.ai.enabled:true}") boolean enabled,
                             @Value("${app.ai.base-url:${AI_BASE_URL:https://api.deepseek.com}}") String baseUrl,
                             @Value("${app.ai.api-key:${AI_API_KEY:}}") String apiKey,
                             @Value("${app.ai.model:${AI_MODEL:deepseek-chat}}") String model,
                             @Value("${app.ai.timeout-ms:20000}") int timeoutMs) {
        this.objectMapper = objectMapper;
        this.model = model;
        if (enabled && apiKey != null && !apiKey.isBlank()) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
            factory.setReadTimeout(Duration.ofMillis(timeoutMs));
            this.restClient = RestClient.builder()
                    .baseUrl(baseUrl)
                    .requestFactory(factory)
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .build();
        } else {
            this.restClient = null;
        }
    }

    public Optional<EvaluationResult> evaluate(String question, String answer, String sceneLabel) {
        if (restClient == null) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.3,
                    "messages", List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
                            Map.of("role", "user", "content",
                                    "面试场景：" + sceneLabel + "\n面试问题：" + question
                                            + "\n学生回答：" + answer)
                    )
            );
            String response = restClient.post()
                    .uri("/chat/completions")
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                return Optional.empty();
            }
            JsonNode data = objectMapper.readTree(stripCodeFence(content));
            BigDecimal logic = score(data.path("logicScore"));
            BigDecimal completeness = score(data.path("completenessScore"));
            BigDecimal expression = score(data.path("expressionScore"));
            BigDecimal total = logic.multiply(new BigDecimal("0.4"))
                    .add(completeness.multiply(new BigDecimal("0.3")))
                    .add(expression.multiply(new BigDecimal("0.3")))
                    .setScale(2, RoundingMode.HALF_UP);
            List<String> suggestions = new ArrayList<>();
            data.path("suggestions").forEach(node -> {
                if (!node.asText().isBlank()) {
                    suggestions.add(node.asText());
                }
            });
            return Optional.of(new EvaluationResult(
                    logic,
                    completeness,
                    expression,
                    total,
                    data.path("evaluation").asText(""),
                    suggestions,
                    EvaluationSourceType.AI,
                    model
            ));
        } catch (Exception ex) {
            log.warn("大模型评分调用失败，降级为规则评分：{}", ex.getMessage());
            return Optional.empty();
        }
    }

    private BigDecimal score(JsonNode node) {
        double value = node.asDouble(0);
        double clamped = Math.max(0, Math.min(100, value));
        return BigDecimal.valueOf(clamped).setScale(2, RoundingMode.HALF_UP);
    }

    private String stripCodeFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('{');
            int end = trimmed.lastIndexOf('}');
            if (start >= 0 && end > start) {
                return trimmed.substring(start, end + 1);
            }
        }
        return trimmed;
    }
}
