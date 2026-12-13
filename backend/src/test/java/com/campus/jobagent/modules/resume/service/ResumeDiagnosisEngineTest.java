package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.enums.DiagnosisSourceType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResumeDiagnosisEngineTest {

    private ResumeStructureParser parser;

    private ResumeDiagnosisEngine engine;

    @BeforeEach
    void setUp() {
        parser = new ResumeStructureParser();
        ResumeAiClient aiClient = new ResumeAiClient(
                new ObjectMapper(), false, "https://api.deepseek.com", "", "deepseek-chat", 1000);
        engine = new ResumeDiagnosisEngine(aiClient, parser);
    }

    @Test
    void shouldFallbackToRuleWhenAiDisabled() {
        ResumeContent content = new ResumeContent(
                "CLASSIC",
                new ResumeContent.Basic("张小明", "13800138000", "zhangxiaoming@example.com", "成都",
                        "Java 后端开发实习生"),
                List.of(new ResumeContent.Education("四川师范大学", "计算机科学与技术", "本科",
                        "2023.09", "2027.06", "主修数据结构与数据库")),
                List.of(),
                List.of(new ResumeContent.Project("校园二手交易平台", "后端负责人", "2025.03", "2025.06",
                        "负责订单模块，接口响应时间降低 40%")),
                List.of("Java", "Spring Boot", "MySQL"),
                "熟悉 Java 后端开发，参与过完整项目交付。");

        ResumeDiagnosisEngine.Outcome outcome = engine.diagnose(content, null, "Java 后端开发实习生");

        assertEquals(DiagnosisSourceType.RULE, outcome.sourceType());
        assertEquals(ResumeDiagnosisEngine.RULE_MODEL_NAME, outcome.modelName());
        assertTrue(outcome.score().doubleValue() > 0 && outcome.score().doubleValue() <= 100);
        assertNotNull(outcome.report());
        assertFalse(outcome.report().dimensions().isEmpty());
        assertFalse(outcome.report().suggestions().isEmpty());
        assertTrue(outcome.report().disclaimer().contains("本地规则"));
        assertTrue(outcome.report().dimensions().stream()
                .anyMatch(dimension -> dimension.name().equals("联系方式")));
    }

    @Test
    void shouldScoreLowerForSparseResume() {
        ResumeContent empty = ResumeContent.empty("CLASSIC");
        String rawText = "张小明\n电话：13800138000";

        ResumeDiagnosisEngine.Outcome outcome = engine.diagnose(empty, rawText, null);

        assertTrue(outcome.score().doubleValue() < 70);
        assertTrue(outcome.report().weaknesses().stream()
                .anyMatch(item -> item.contains("教育经历")));
        assertTrue(outcome.report().suggestions().stream()
                .anyMatch(item -> item.contains("项目")));
    }

    @Test
    void shouldRejectEmptyResume() {
        assertThrows(BizException.class, () -> engine.diagnose(ResumeContent.empty("CLASSIC"), "   ", null));
    }
}