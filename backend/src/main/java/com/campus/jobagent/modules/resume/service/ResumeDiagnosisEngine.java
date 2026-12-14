package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.enums.DiagnosisSourceType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 简历诊断引擎。优先调用大模型，未配置或调用失败时降级为本地规则诊断，
 * 并在报告的 disclaimer 中明确说明来源，绝不把规则结果标成 AI 结果。
 */
@Component
public class ResumeDiagnosisEngine {

    public static final String RULE_MODEL_NAME = "LOCAL_RULE_DIAGNOSIS_V1";

    private static final String RULE_DISCLAIMER =
            "本次为本地规则诊断（未调用大模型），结论基于简历字段完整度与关键词匹配，仅供参考。";

    private final ResumeAiClient aiClient;

    private final ResumeStructureParser structureParser;

    public ResumeDiagnosisEngine(ResumeAiClient aiClient, ResumeStructureParser structureParser) {
        this.aiClient = aiClient;
        this.structureParser = structureParser;
    }

    public Outcome diagnose(ResumeContent content, String rawText, String targetPosition) {
        String contentText = structureParser.renderContentText(content);
        String raw = rawText == null ? "" : rawText.trim();
        String combined = (contentText.isBlank() ? raw : contentText + "\n" + raw).trim();
        if (combined.isBlank()) {
            throw new BizException(ResultCode.PARAM_INVALID, "简历内容为空，请先上传简历或补全结构化内容");
        }
        Optional<ResumeAiClient.AiOutcome> aiOutcome = aiClient.diagnose(combined, targetPosition);
        if (aiOutcome.isPresent()) {
            ResumeAiClient.AiOutcome value = aiOutcome.get();
            return new Outcome(value.score(), value.report(), DiagnosisSourceType.AI,
                    aiClient.getModelName());
        }
        return ruleDiagnose(content, combined, targetPosition);
    }

    private Outcome ruleDiagnose(ResumeContent content, String text, String targetPosition) {
        ResumeContent.Basic basic = content == null ? null : content.basic();
        List<DiagnosisReport.Dimension> dimensions = new ArrayList<>();
        List<String> advantages = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        int contactScore = 0;
        List<String> missingContact = new ArrayList<>();
        if (basic != null && hasText(basic.name())) {
            contactScore += 34;
        } else {
            missingContact.add("姓名");
        }
        if (basic != null && hasText(basic.phone())) {
            contactScore += 33;
        } else {
            missingContact.add("手机号");
        }
        if (basic != null && hasText(basic.email())) {
            contactScore += 33;
        } else {
            missingContact.add("邮箱");
        }
        dimensions.add(new DiagnosisReport.Dimension("联系方式", contactScore,
                missingContact.isEmpty() ? "姓名、手机号、邮箱齐全" : "缺少：" + String.join("、", missingContact)));
        if (contactScore == 100) {
            advantages.add("联系方式完整，企业 HR 可以直接联系到你");
        } else {
            weaknesses.add("联系方式不完整，缺少" + String.join("、", missingContact));
            suggestions.add("在简历顶部补全" + String.join("、", missingContact) + "，避免 HR 无法联系");
        }

        int educationScore = 40;
        String educationComment = "未识别到教育经历";
        if (content != null && !content.education().isEmpty()) {
            ResumeContent.Education education = content.education().get(0);
            boolean hasSchool = hasText(education.school());
            boolean hasMajor = hasText(education.major());
            boolean hasDegree = hasText(education.degree());
            if (hasSchool && hasMajor && hasDegree) {
                educationScore = 100;
                educationComment = education.school() + " " + education.major() + " " + education.degree();
                advantages.add("教育背景清晰：%s %s".formatted(education.school(), education.degree()));
            } else if (hasSchool) {
                educationScore = 70;
                educationComment = "学校已识别，专业或学历缺失";
                weaknesses.add("教育经历缺少专业或学历信息");
                suggestions.add("补充就读专业、学历层次与起止时间，便于岗位学历硬性条件匹配");
            }
        } else {
            weaknesses.add("简历中没有可识别的教育经历");
            suggestions.add("新增教育经历，写明学校、专业、学历与就读时间");
        }
        dimensions.add(new DiagnosisReport.Dimension("教育背景", educationScore, educationComment));

        int experienceCount = content == null ? 0 : content.experience().size();
        int experienceScore = experienceCount == 0 ? 40 : (experienceCount == 1 ? 80 : 100);
        dimensions.add(new DiagnosisReport.Dimension("实习/工作经历", experienceScore,
                experienceCount == 0 ? "未识别到实习或工作经历" : "识别到 " + experienceCount + " 段经历"));
        if (experienceCount == 0) {
            weaknesses.add("缺少实习或工作经历，岗位竞争力偏弱");
            suggestions.add("补充至少一段实习、兼职或校内实践经历，写明职责与量化成果");
        } else {
            advantages.add("已有 " + experienceCount + " 段实习/工作经历，具备实践基础");
            if (!hasQuantifiedResult(text)) {
                suggestions.add("在经历描述中加入可量化成果，例如“接口响应时间优化 40%”");
            }
        }

        int projectCount = content == null ? 0 : content.project().size();
        int projectScore = projectCount == 0 ? 40 : (projectCount == 1 ? 80 : 100);
        dimensions.add(new DiagnosisReport.Dimension("项目经历", projectScore,
                projectCount == 0 ? "未识别到项目经历" : "识别到 " + projectCount + " 个项目"));
        if (projectCount == 0) {
            weaknesses.add("缺少项目经历，难以体现解决问题的能力");
            suggestions.add("补充 1 至 2 个课程设计或竞赛项目，写清你的角色、技术方案与结果");
        } else {
            advantages.add("项目经历可支撑技术或业务能力描述");
        }

        int skillCount = content == null ? 0 : content.skills().size();
        int skillScore = switch (skillCount) {
            case 0 -> 40;
            case 1, 2 -> 60;
            case 3, 4, 5 -> 80;
            default -> 100;
        };
        dimensions.add(new DiagnosisReport.Dimension("技能储备", skillScore,
                skillCount == 0 ? "未识别到技能关键词" : "识别到 " + skillCount + " 项技能"));
        if (skillCount == 0) {
            weaknesses.add("没有明确的技能罗列，关键词检索命中率低");
            suggestions.add("用项目符号列出技能，例如 Java、Spring Boot、MySQL、Git");
        } else if (skillCount < 3) {
            suggestions.add("技能条目偏少，建议补充工具、框架与语言三类技能");
        }

        int expressionScore = 40;
        String selfEvaluation = content == null ? null : content.selfEvaluation();
        if (hasText(selfEvaluation)) {
            expressionScore = selfEvaluation.length() >= 80 ? 100 : (selfEvaluation.length() >= 30 ? 80 : 60);
        }
        if (content != null && content.basic() != null && hasText(content.basic().jobIntention())) {
            expressionScore = Math.min(100, expressionScore + 10);
        }
        dimensions.add(new DiagnosisReport.Dimension("表达规范度", expressionScore,
                hasText(selfEvaluation) ? "包含自我评价" : "缺少自我评价与求职意向"));
        if (!hasText(selfEvaluation)) {
            suggestions.add("补充 3 至 5 句自我评价，说明优势、岗位理解与职业规划");
        }

        int baseScore = weightedAverage(List.of(
                new Weighted(contactScore, 15),
                new Weighted(educationScore, 15),
                new Weighted(experienceScore, 25),
                new Weighted(projectScore, 20),
                new Weighted(skillScore, 15),
                new Weighted(expressionScore, 10)));

        int finalScore = baseScore;
        if (hasText(targetPosition)) {
            int matchScore = keywordMatchScore(text, targetPosition, content);
            dimensions.add(new DiagnosisReport.Dimension("目标岗位匹配度", matchScore,
                    "目标岗位：" + targetPosition + "，简历关键词命中度 " + matchScore + "%"));
            finalScore = (int) Math.round(baseScore * 0.8 + matchScore * 0.2);
            if (matchScore < 50) {
                weaknesses.add("简历内容与目标岗位「" + targetPosition + "」的关键词重合度偏低");
                suggestions.add("对照岗位 JD 补充相关技术栈与项目关键词，提高筛选命中率");
            } else {
                advantages.add("简历关键词与目标岗位「" + targetPosition + "」匹配度较高");
            }
        }

        if (advantages.isEmpty()) {
            advantages.add("简历已具备基础信息，可以继续完善后投递");
        }
        if (weaknesses.isEmpty()) {
            weaknesses.add("未发现明显缺失项，建议进一步量化成果并针对岗位定制内容");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("保持一页篇幅，按岗位 JD 调整项目与技能排序");
        }

        String summary = "本地规则诊断综合得分 " + finalScore + " 分："
                + (finalScore >= 80 ? "结构完整、内容较充分。" : finalScore >= 60
                ? "基本可用，仍有关键信息需要补全。" : "信息缺失较多，建议先补全基础字段再投递。");

        DiagnosisReport report = new DiagnosisReport(
                limit(advantages, 4),
                limit(weaknesses, 4),
                limit(suggestions, 4),
                summary,
                dimensions,
                RULE_DISCLAIMER);
        return new Outcome(BigDecimal.valueOf(finalScore).setScale(2, RoundingMode.HALF_UP),
                report, DiagnosisSourceType.RULE, RULE_MODEL_NAME);
    }

    private int keywordMatchScore(String text, String targetPosition, ResumeContent content) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String token : targetPosition.split("[\\s、,，/|]+")) {
            if (token.length() >= 2) {
                tokens.add(token.toLowerCase());
            }
        }
        String lowerText = text.toLowerCase();
        if (content != null) {
            content.skills().forEach(skill -> lowerText.contains(skill.toLowerCase()));
        }
        if (tokens.isEmpty()) {
            return 60;
        }
        int hits = 0;
        for (String token : tokens) {
            if (lowerText.contains(token)) {
                hits++;
            }
        }
        int ratio = (int) Math.round(hits * 100.0 / tokens.size());
        if (content != null) {
            String joinedSkills = String.join(" ", content.skills()).toLowerCase();
            for (String token : tokens) {
                if (joinedSkills.contains(token)) {
                    ratio = Math.min(100, ratio + 10);
                }
            }
        }
        return Math.max(30, Math.min(100, ratio));
    }

    private int weightedAverage(List<Weighted> items) {
        int totalWeight = items.stream().mapToInt(Weighted::weight).sum();
        double sum = 0;
        for (Weighted item : items) {
            sum += item.score() * item.weight();
        }
        return (int) Math.round(sum / totalWeight);
    }

    private boolean hasQuantifiedResult(String text) {
        return text.matches("(?s).*\\d+\\s*(%|％|人|次|条|个|倍|秒|ms|万).*");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private List<String> limit(List<String> values, int max) {
        if (values.size() <= max) {
            return values;
        }
        return new ArrayList<>(values.subList(0, max));
    }

    private record Weighted(int score, int weight) {
    }

    public record Outcome(
            BigDecimal score,
            DiagnosisReport report,
            DiagnosisSourceType sourceType,
            String modelName
    ) {
    }
}