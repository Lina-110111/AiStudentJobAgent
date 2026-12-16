package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.enums.MatchSourceType;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 岗位匹配规则引擎。
 *
 * <p>按团队约定，AI 模型调用由组长统一封装；在统一 AI 客户端落地前，
 * 本模块先使用本地可解释规则完成匹配，并通过 sourceType=RULE 明确标注来源，
 * 不把规则结果冒充为大模型输出。</p>
 *
 * <p>评分维度：技能 50%、学历 25%、求职意向 25%。</p>
 */
@Service
public class JobMatchService {

    public static final MatchSourceType SOURCE_TYPE = MatchSourceType.RULE;

    public static final String MODEL_NAME = "local-rule-v1";

    private static final double SKILL_WEIGHT = 0.5;

    private static final double EDUCATION_WEIGHT = 0.25;

    private static final double INTENTION_WEIGHT = 0.25;

    private static final List<String> DEGREE_KEYWORDS =
            List.of("博士", "硕士", "研究生", "本科", "大专", "专科", "高职", "中专", "高中");

    private static final String DISCLAIMER = "匹配结果由本地规则计算，仅作为求职辅助参考，不代表企业最终录用决定。";

    /**
     * 基于学生档案进行匹配（简历未提供时的兜底口径）。
     */
    public MatchOutcome analyze(StudentProfile profile, JobPost job) {
        return analyze(job, ProfileView.of(profile), "学生个人档案");
    }

    /**
     * 按“简历优先、档案兜底”的匹配口径计算。
     *
     * @param job        岗位
     * @param view       匹配输入，为空表示既没有可用简历也没有学生档案
     * @param dataSource 本次匹配使用的数据来源说明，便于在匹配理由中标注
     */
    public MatchOutcome analyze(JobPost job, ProfileView view, String dataSource) {
        List<String> reasons = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        if (view == null) {
            reasons.add("未找到学生档案或简历内容，暂时无法进行岗位匹配。");
            suggestions.add("请先在个人档案中补充学历、技能和求职意向，或上传简历并完成解析，再发起匹配。");
            return new MatchOutcome(
                    BigDecimal.ZERO,
                    "未获取到技能信息",
                    "未获取到学历信息",
                    "未获取到求职意向",
                    reasons,
                    suggestions);
        }

        String jobText = joinText(job.getJobName(), job.getJobType(), job.getJobDescription(), job.getRequirements());

        double skillScore = scoreSkills(view.skills(), jobText, reasons, suggestions);
        double educationScore = scoreEducation(view.education(), job.getEducationRequirement(),
                reasons, suggestions);
        double intentionScore = scoreIntention(view.jobIntention(), jobText, reasons, suggestions);

        double total = skillScore * SKILL_WEIGHT
                + educationScore * EDUCATION_WEIGHT
                + intentionScore * INTENTION_WEIGHT;
        BigDecimal matchScore = BigDecimal.valueOf(total)
                .setScale(2, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(100));

        reasons.add(0, "综合匹配度 " + matchScore.toPlainString()
                + " 分（技能 50%、学历 25%、求职意向 25%）。");
        reasons.add(1, "匹配数据来源：" + (isBlank(dataSource) ? "学生个人档案" : dataSource) + "。");

        return new MatchOutcome(
                matchScore,
                describeSkill(view.skills(), jobText),
                describeEducation(view.education(), job.getEducationRequirement()),
                describeIntention(view.jobIntention(), jobText),
                reasons,
                suggestions);
    }

    /**
     * 匹配输入：技能、学历、求职意向。简历与学生档案统一转换为本结构后再评分。
     */
    public record ProfileView(String skills, String education, String jobIntention) {

        public static ProfileView of(StudentProfile profile) {
            if (profile == null) {
                return null;
            }
            return new ProfileView(profile.getSkills(), profile.getEducation(), profile.getJobIntention());
        }

        /**
         * 从简历结构化内容提取匹配要素：技能列表、最高学历、求职意向（缺失时回退到最近一段经历的岗位）。
         */
        public static ProfileView of(ResumeContent content) {
            if (content == null) {
                return null;
            }
            String skills = content.skills().stream()
                    .filter(item -> item != null && !item.isBlank())
                    .map(String::trim)
                    .collect(Collectors.joining("、"));
            String education = highestDegree(content.education());
            String intention = content.basic() == null ? null : content.basic().jobIntention();
            if (intention == null || intention.isBlank()) {
                intention = content.experience().stream()
                        .map(ResumeContent.Experience::position)
                        .filter(item -> item != null && !item.isBlank())
                        .reduce((first, second) -> second)
                        .orElse(null);
            }
            if (skills.isBlank() && (education == null || education.isBlank())
                    && (intention == null || intention.isBlank())) {
                return null;
            }
            return new ProfileView(skills, education, intention);
        }

        private static String highestDegree(List<ResumeContent.Education> educationList) {
            String highest = null;
            int highestLevel = 0;
            for (ResumeContent.Education education : educationList) {
                if (education == null || education.degree() == null || education.degree().isBlank()) {
                    continue;
                }
                int level = degreeLevel(education.degree());
                if (level >= highestLevel) {
                    highestLevel = level;
                    highest = education.degree().trim();
                }
            }
            return highest;
        }
    }

    private double scoreSkills(String skills, String jobText, List<String> reasons, List<String> suggestions) {
        Set<String> tokens = splitTokens(skills);
        if (tokens.isEmpty() || jobText.isBlank()) {
            suggestions.add("在个人档案中补充技能关键词，可提升岗位匹配的准确度。");
            return 0;
        }
        List<String> matched = tokens.stream()
                .filter(token -> jobText.contains(stripSpaces(token)))
                .toList();
        double rate = (double) matched.size() / tokens.size();
        double score = rate * 100;
        if (!matched.isEmpty()) {
            reasons.add("技能匹配：岗位要求中命中 " + String.join("、", matched) + "。");
        } else {
            reasons.add("技能匹配：暂未在岗位要求中命中档案技能关键词。");
            suggestions.add("对照岗位任职要求补充相关技能说明或项目经历。");
        }
        if (score < 60) {
            suggestions.add("建议优先补充岗位要求中的核心技能，再尝试申请。");
        }
        return score;
    }

    private double scoreEducation(String studentEducation, String requirement,
                                  List<String> reasons, List<String> suggestions) {
        int studentLevel = degreeLevel(studentEducation);
        int requiredLevel = degreeLevel(requirement);
        if (requiredLevel <= 0) {
            reasons.add("学历匹配：岗位未明确学历要求。");
            return 70;
        }
        if (studentLevel <= 0) {
            reasons.add("学历匹配：个人档案未填写学历信息。");
            suggestions.add("在个人档案中填写当前学历，便于系统判断学历是否符合要求。");
            return 40;
        }
        if (studentLevel >= requiredLevel) {
            reasons.add("学历匹配：当前学历满足岗位学历要求。");
            return 100;
        }
        if (studentLevel == requiredLevel - 1) {
            reasons.add("学历匹配：当前学历略低于岗位要求，可尝试投递并说明实践经历。");
            suggestions.add("如学历不满足硬性要求，可用实习或项目经历补充竞争力。");
            return 60;
        }
        reasons.add("学历匹配：当前学历与岗位要求存在差距。");
        suggestions.add("建议优先投递学历要求匹配的岗位。");
        return 30;
    }

    private double scoreIntention(String intention, String jobText, List<String> reasons, List<String> suggestions) {
        Set<String> tokens = splitTokens(intention);
        if (tokens.isEmpty()) {
            suggestions.add("补充求职意向（如目标岗位、期望城市），可提高匹配参考价值。");
            return 40;
        }
        long matched = tokens.stream()
                .filter(token -> jobText.contains(stripSpaces(token)))
                .count();
        double score = matched > 0 ? 100 : 30;
        if (matched > 0) {
            reasons.add("求职意向匹配：岗位方向与求职意向存在重合。");
        } else {
            reasons.add("求职意向匹配：岗位方向与填写的求职意向重合度较低。");
            suggestions.add("可关注与求职意向更接近的岗位，或确认意向描述是否需要细化。");
        }
        return score;
    }

    private String describeSkill(String skills, String jobText) {
        Set<String> tokens = splitTokens(skills);
        if (tokens.isEmpty()) {
            return "未填写技能信息";
        }
        List<String> matched = tokens.stream()
                .filter(token -> jobText.contains(stripSpaces(token)))
                .toList();
        return "档案技能 " + tokens.size() + " 项，命中 " + matched.size() + " 项"
                + (matched.isEmpty() ? "" : "：" + String.join("、", matched));
    }

    private String describeEducation(String studentEducation, String requirement) {
        String student = isBlank(studentEducation) ? "未填写" : studentEducation;
        String required = isBlank(requirement) ? "不限" : requirement;
        return "学生学历：" + student + "；岗位要求：" + required;
    }

    private String describeIntention(String intention, String jobText) {
        if (isBlank(intention)) {
            return "未填写求职意向";
        }
        Set<String> tokens = splitTokens(intention);
        long matched = tokens.stream().filter(token -> jobText.contains(stripSpaces(token))).count();
        return "求职意向：" + intention + "；与岗位描述重合关键词 " + matched + " 个";
    }

    private static int degreeLevel(String text) {
        if (isBlank(text)) {
            return 0;
        }
        for (int index = 0; index < DEGREE_KEYWORDS.size(); index++) {
            if (text.contains(DEGREE_KEYWORDS.get(index))) {
                return DEGREE_KEYWORDS.size() - index;
            }
        }
        return 0;
    }

    private Set<String> splitTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (isBlank(text)) {
            return tokens;
        }
        for (String part : text.split("[，,、;；/|]+")) {
            String token = part.trim();
            if (token.length() >= 2) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private String joinText(String... values) {
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            if (!isBlank(value)) {
                builder.append(value).append(' ');
            }
        }
        return stripSpaces(builder.toString()).toLowerCase(Locale.ROOT);
    }

    private String stripSpaces(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 规则匹配结果。
     */
    public record MatchOutcome(
            BigDecimal matchScore,
            String skillMatch,
            String educationMatch,
            String intentionMatch,
            List<String> matchReasons,
            List<String> improvementSuggestions
    ) {

        public String reasonText() {
            return String.join("\n", matchReasons);
        }

        public String suggestionText() {
            return String.join("\n", improvementSuggestions);
        }

        public String disclaimer() {
            return DISCLAIMER;
        }
    }
}
