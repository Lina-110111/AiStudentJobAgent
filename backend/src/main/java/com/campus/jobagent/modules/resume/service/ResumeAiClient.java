package com.campus.jobagent.modules.resume.service;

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
 * 简历诊断大模型客户端。统一使用 OpenAI 兼容协议，
 * 配置项与 AI 面试、政策问答共用 app.ai.*，未配置时回落到 AI_BASE_URL、AI_API_KEY、AI_MODEL。
 * 未配置 api-key 或调用失败时返回空结果，由本地规则诊断兜底，不伪造 AI 结果。
 */
@Component
public class ResumeAiClient {

    private static final Logger log = LoggerFactory.getLogger(ResumeAiClient.class);

    private static final String SYSTEM_PROMPT = """
            你是一名校园招聘简历顾问。请阅读学生简历，针对目标岗位给出诊断。
            只输出 JSON，不要输出任何解释性文字，格式如下：
            {"score":78,
             "advantages":["优势1","优势2"],
             "weaknesses":["不足1","不足2"],
             "suggestions":["修改建议1","修改建议2"],
             "summary":"整体评价",
             "dimensions":[{"name":"结构完整性","score":80,"comment":"说明"}]}
            score 与 dimensions[].score 均为 0 到 100 的整数；
            dimensions 至少包含结构完整性、内容匹配度、表达规范度三项；
            advantages、weaknesses、suggestions 各 2 到 4 条，必须基于简历中真实存在的信息。
            """;

    private final ObjectMapper objectMapper;

    private final RestClient restClient;

    private final String model;

    public ResumeAiClient(ObjectMapper objectMapper,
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

    public boolean isAvailable() {
        return restClient != null;
    }

    public String getModelName() {
        return model;
    }

    public Optional<AiOutcome> diagnose(String resumeText, String targetPosition) {
        if (restClient == null) {
            return Optional.empty();
        }
        try {
            String safeText = resumeText.length() > 6000 ? resumeText.substring(0, 6000) : resumeText;
            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.2,
                    "messages", List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
                            Map.of("role", "user", "content",
                                    "目标岗位：" + (targetPosition == null || targetPosition.isBlank()
                                            ? "未明确，按简历求职意向判断" : targetPosition)
                                            + "\n简历内容：\n" + safeText)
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
            BigDecimal score = clampScore(data.path("score").asInt(0));
            List<String> advantages = readList(data.path("advantages"));
            List<String> weaknesses = readList(data.path("weaknesses"));
            List<String> suggestions = readList(data.path("suggestions"));
            if (advantages.isEmpty() && weaknesses.isEmpty() && suggestions.isEmpty()) {
                return Optional.empty();
            }
            List<DiagnosisReport.Dimension> dimensions = new ArrayList<>();
            data.path("dimensions").forEach(node -> {
                String name = node.path("name").asText("");
                if (!name.isBlank()) {
                    dimensions.add(new DiagnosisReport.Dimension(
                            name,
                            clampScore(node.path("score").asInt(0)).intValue(),
                            node.path("comment").asText("")));
                }
            });
            if (dimensions.isEmpty()) {
                dimensions.addAll(defaultDimensions());
            }
            String summary = data.path("summary").asText("");
            DiagnosisReport report = new DiagnosisReport(
                    advantages,
                    weaknesses,
                    suggestions,
                    summary,
                    dimensions,
                    "本报告由大模型生成，仅作修改参考，请自行核实内容真实性。");
            return Optional.of(new AiOutcome(score, report));
        } catch (Exception exception) {
            log.warn("简历诊断大模型调用失败，降级为本地规则诊断：{}", exception.getMessage());
            return Optional.empty();
        }
    }

    private List<String> readList(JsonNode node) {
        List<String> values = new ArrayList<>();
        node.forEach(item -> {
            String text = item.asText("");
            if (!text.isBlank()) {
                values.add(text);
            }
        });
        return values;
    }

    private List<DiagnosisReport.Dimension> defaultDimensions() {
        return List.of(
                new DiagnosisReport.Dimension("结构完整性", 70, "大模型未返回维度评分，使用默认值"),
                new DiagnosisReport.Dimension("内容匹配度", 70, "大模型未返回维度评分，使用默认值"),
                new DiagnosisReport.Dimension("表达规范度", 70, "大模型未返回维度评分，使用默认值"));
    }

    private BigDecimal clampScore(int value) {
        int clamped = Math.max(0, Math.min(100, value));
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

    public record AiOutcome(BigDecimal score, DiagnosisReport report) {
    }
}