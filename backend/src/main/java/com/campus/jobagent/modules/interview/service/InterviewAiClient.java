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

    /** 系统提示词：限定模型角色，并强制只返回 JSON，方便程序解析 */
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

    /**
     * 构造 AI 客户端。
     *
     * <p>只有「启用 AI 且配置了 api-key」才创建 RestClient，否则 restClient 为 null，
     * 后续评分直接走规则兜底，不会在每次请求时才发现配置缺失。</p>
     *
     * @param enabled   是否启用 AI 评分
     * @param baseUrl   OpenAI 兼容接口地址，默认 DeepSeek
     * @param apiKey    接口密钥，只从环境变量读取
     * @param model     模型名称
     * @param timeoutMs 连接与读取超时，防止外部服务拖垮接口
     */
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

    /**
     * 调用大模型对一条回答评分。
     *
     * <p>任何异常（超时、网络错误、返回不是 JSON、字段缺失）都捕获并返回 Optional.empty，
     * 由上层降级为规则评分，保证面试功能不依赖外部服务可用性。</p>
     *
     * @param question   面试问题
     * @param answer     学生回答
     * @param sceneLabel 场景中文名，写入提示词帮助模型理解语境
     * @return 评分结果；AI 不可用或结果无法解析时返回 Optional.empty
     */
    public Optional<EvaluationResult> evaluate(String question, String answer, String sceneLabel) {
        if (restClient == null) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.3, // 低温度让评分更稳定，减少同一份答案分数大幅波动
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
            // 总分权重：逻辑性 40%、完整性 30%、表达力 30%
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

    /**
     * 读取单个维度分数并夹紧到 0—100，防止模型返回越界值。
     *
     * @param node JSON 中的分数字段
     * @return 两位小数的分数
     */
    private BigDecimal score(JsonNode node) {
        double value = node.asDouble(0);
        double clamped = Math.max(0, Math.min(100, value));
        return BigDecimal.valueOf(clamped).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 去掉模型输出可能携带的 Markdown 代码块标记，只保留 JSON 主体。
     *
     * @param content 模型原始输出
     * @return 可解析的 JSON 字符串
     */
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
