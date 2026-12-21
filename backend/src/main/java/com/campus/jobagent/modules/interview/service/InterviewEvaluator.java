/*
 * 【AI 面试训练模块】评分策略与规则兜底
 * 功能：优先使用大模型评分，失败时用规则评分兜底。
 * 逻辑：规则分按字数、结构词、因果词、举例、口头语估算逻辑性/完整性/表达力，再按 0.4/0.3/0.3 加权求总分，并生成对应改进建议。
 */
package com.campus.jobagent.modules.interview.service;

import com.campus.jobagent.modules.interview.enums.EvaluationSourceType;
import com.campus.jobagent.modules.interview.enums.InterviewSceneType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 面试回答评分器：优先调用大模型，失败或未配置时降级为规则评分，保证接口不因外部依赖不可用而失败。
 */
@Component
public class InterviewEvaluator {

    private static final String[] STRUCTURE_WORDS = {"首先", "其次", "然后", "最后", "第一", "第二", "第三"};
    private static final String[] CAUSAL_WORDS = {"因为", "所以", "因此", "由于"};
    private static final String[] EXAMPLE_WORDS = {"例如", "比如", "举个例子"};
    private static final String[] FILLER_WORDS = {"嗯", "那个", "就是说", "然后然后"};

    private final InterviewAiClient aiClient;

    public InterviewEvaluator(InterviewAiClient aiClient) {
        this.aiClient = aiClient;
    }

    public EvaluationResult evaluate(String question, String answer, InterviewSceneType sceneType) {
        return aiClient.evaluate(question, answer, sceneLabel(sceneType))
                .orElseGet(() -> ruleBased(answer));
    }

    private String sceneLabel(InterviewSceneType sceneType) {
        return switch (sceneType) {
            case TECH -> "技术岗";
            case MANAGEMENT -> "管理岗";
            case COMPREHENSIVE -> "综合素质";
        };
    }

    private EvaluationResult ruleBased(String rawAnswer) {
        String answer = rawAnswer == null ? "" : rawAnswer.trim();
        int length = answer.length();
        int structureHits = countHits(answer, STRUCTURE_WORDS);
        boolean hasCausal = containsAny(answer, CAUSAL_WORDS);
        boolean hasExample = containsAny(answer, EXAMPLE_WORDS);
        int fillerHits = countHits(answer, FILLER_WORDS);
        int sentenceCount = countSentences(answer);

        int completeness = completenessScore(length);
        int logic = 60 + Math.min(15, structureHits * 4)
                + (hasCausal ? 6 : 0)
                + (hasExample ? 5 : 0)
                + (length >= 300 ? 6 : 0);
        logic = Math.min(100, logic);
        if (length < 40) {
            logic = Math.min(logic, 55);
        }

        int expression = 72;
        if (sentenceCount >= 3) {
            expression += 8;
        }
        if (sentenceCount > 0 && length / sentenceCount >= 12 && length / sentenceCount <= 70) {
            expression += 8;
        }
        expression -= Math.min(15, fillerHits * 5);
        if (length < 30) {
            expression = Math.min(expression, 60);
        }
        expression = Math.max(0, Math.min(100, expression));

        BigDecimal logicScore = BigDecimal.valueOf(logic).setScale(2, RoundingMode.HALF_UP);
        BigDecimal completenessScore = BigDecimal.valueOf(completeness).setScale(2, RoundingMode.HALF_UP);
        BigDecimal expressionScore = BigDecimal.valueOf(expression).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalScore = logicScore.multiply(new BigDecimal("0.4"))
                .add(completenessScore.multiply(new BigDecimal("0.3")))
                .add(expressionScore.multiply(new BigDecimal("0.3")))
                .setScale(2, RoundingMode.HALF_UP);

        String evaluation = "本次回答共 " + length + " 字、约 " + sentenceCount + " 句，"
                + (structureHits > 0 ? "使用了层次词组织内容，" : "未使用明显的层次结构，")
                + (hasCausal ? "并能说明因果关系。" : "对因果与结论的说明偏少。");

        return new EvaluationResult(
                logicScore,
                completenessScore,
                expressionScore,
                totalScore,
                evaluation,
                suggestions(completeness, logic, expression, hasExample),
                EvaluationSourceType.RULE,
                null
        );
    }

    private int completenessScore(int length) {
        if (length < 50) {
            return 45;
        }
        if (length < 120) {
            return 62;
        }
        if (length < 250) {
            return 75;
        }
        if (length < 500) {
            return 85;
        }
        return 92;
    }

    private List<String> suggestions(int completeness, int logic, int expression, boolean hasExample) {
        List<String> suggestions = new ArrayList<>();
        if (completeness < 70) {
            suggestions.add("回答偏简短，建议按 STAR 法则补充背景、任务、行动和结果。");
        }
        if (logic < 75) {
            suggestions.add("建议使用“首先、其次、最后”等结构词组织回答，突出因果与结论。");
        }
        if (expression < 75) {
            suggestions.add("建议减少“嗯、那个”等口头语，并控制单句长度，让表达更清晰。");
        }
        if (!hasExample) {
            suggestions.add("建议补充一个具体案例或数据，增强回答的说服力。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("回答结构完整，可继续补充量化结果，进一步提升说服力。");
        }
        return suggestions;
    }

    private int countHits(String text, String[] words) {
        int hits = 0;
        for (String word : words) {
            if (text.contains(word)) {
                hits++;
            }
        }
        return hits;
    }

    private boolean containsAny(String text, String[] words) {
        return countHits(text, words) > 0;
    }

    private int countSentences(String text) {
        if (text.isBlank()) {
            return 0;
        }
        String[] parts = text.split("[。！？!?\\n]+");
        int count = 0;
        for (String part : parts) {
            if (!part.isBlank()) {
                count++;
            }
        }
        return Math.max(count, 1);
    }
}
