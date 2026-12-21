package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.modules.resume.dto.ResumeContent;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本地规则简历结构化解析器。
 * <p>
 * 只依赖正则与关键词，不调用大模型，因此结果可复现、可解释；
 * parser_name 记录为 LOCAL_RULE_PARSER_V1，避免与 AI 结果混淆。
 * 中文简历写法差异较大，解析结果允许学生在前端在线编辑补全。
 */
@Component
public class ResumeStructureParser {

    public static final String PARSER_NAME = "LOCAL_RULE_PARSER_V1";

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(1[3-9]\\d{9})(?!\\d)");

    /** 带标签的姓名写法，例如「姓名：黄艺艺」「名字 张三」。 */
    private static final Pattern NAME_LABEL_PATTERN =
            Pattern.compile("(?:姓名|名字)\\s*[：:]\\s*([\\u4e00-\\u9fa5]{2,4})");

    private static final Pattern DATE_RANGE_PATTERN = Pattern.compile(
            "((?:19|20)\\d{2}\\s*[./年-]\\s*\\d{1,2}\\s*月?)"
                    + "\\s*(?:-|–|—|~|至|到)+\\s*"
                    + "((?:19|20)\\d{2}\\s*[./年-]\\s*\\d{1,2}\\s*月?|至今|今|现在)");

    private static final List<String> SKILL_KEYWORDS = List.of(
            "Java", "Spring Boot", "Spring Cloud", "MyBatis", "MySQL", "Redis", "Maven", "Git",
            "Linux", "Docker", "Kubernetes", "Nginx", "Kafka",
            "Vue", "Vue3", "TypeScript", "JavaScript", "HTML", "CSS", "Element Plus", "ECharts",
            "Node.js", "Axios", "Vite",
            "Python", "C++", "C#", "Go", "SQL", "Pandas", "NumPy", "PyTorch", "TensorFlow",
            "机器学习", "深度学习", "数据分析", "数据可视化", "爬虫", "算法", "数据结构",
            "Spring", "Hadoop", "Spark", "Hive", "OpenCV", "MATLAB",
            "Excel", "Word", "PowerPoint", "Axure", "PRD", "Visio", "Photoshop",
            "英语四级", "英语六级", "专四", "专八", "雅思", "托福",
            "沟通能力", "团队协作", "项目管理", "文案", "新媒体运营"
    );

    private static final List<String> DEGREE_KEYWORDS = List.of("博士", "硕士", "本科", "学士", "专科", "大专", "高中");

    private static final List<String> SCHOOL_KEYWORDS = List.of("大学", "学院", "学校", "中学", "研究院");

    private static final List<String> COMPANY_KEYWORDS =
            List.of("公司", "集团", "银行", "事务所", "研究院", "工作室", "医院", "中心", "科技", "局", "厂");

    private static final List<String> POSITION_KEYWORDS = List.of("实习生", "工程师", "开发", "助理", "专员",
            "经理", "运营", "分析师", "设计师", "教师", "主管", "助教");

    private static final List<String> ROLE_KEYWORDS = List.of("负责人", "组长", "成员", "主导", "队长", "开发者", "参与者");

    private static final List<String> SECTION_EDUCATION = List.of("教育背景", "教育经历", "学习经历", "教育情况");
    private static final List<String> SECTION_EXPERIENCE =
            List.of("实习经历", "工作经历", "实践经历", "工作经验", "实习经验", "职业经历");
    private static final List<String> SECTION_PROJECT = List.of("项目经历", "项目经验", "项目实践", "科研经历");
    private static final List<String> SECTION_SKILL = List.of("专业技能", "技能特长", "技能清单", "技术栈", "技能");
    private static final List<String> SECTION_SELF =
            List.of("自我评价", "个人评价", "自我介绍", "个人总结", "个人优势", "综合评价");
    private static final List<String> SECTION_OTHER =
            List.of("获奖情况", "荣誉奖项", "证书", "校园经历", "兴趣爱好", "社团经历");

    public ResumeContent parse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return ResumeContent.empty(null);
        }
        List<String> lines = rawText.lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .toList();

        SectionBuckets buckets = splitSections(lines);
        ResumeContent.Basic basic = parseBasic(lines, buckets);
        List<ResumeContent.Education> education = parseEducation(buckets.education);
        List<ResumeContent.Experience> experience = parseExperience(buckets.experience);
        List<ResumeContent.Project> project = parseProject(buckets.project);
        List<String> skills = parseSkills(buckets.skill, rawText);
        String selfEvaluation = joinLimited(buckets.selfEvaluation, 500);

        return new ResumeContent(null, basic, education, experience, project, skills, selfEvaluation);
    }

    /**
     * 将结构化内容还原为可读文本，供诊断提示词与规则打分共用。
     */
    public String renderContentText(ResumeContent content) {
        if (content == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        ResumeContent.Basic basic = content.basic();
        if (basic != null) {
            appendLine(builder, "姓名", basic.name());
            appendLine(builder, "电话", basic.phone());
            appendLine(builder, "邮箱", basic.email());
            appendLine(builder, "城市", basic.city());
            appendLine(builder, "求职意向", basic.jobIntention());
        }
        appendLine(builder, "技能", String.join("、", content.skills()));
        for (ResumeContent.Education item : content.education()) {
            builder.append("教育经历：")
                    .append(nullSafe(item.school())).append(' ')
                    .append(nullSafe(item.major())).append(' ')
                    .append(nullSafe(item.degree())).append(' ')
                    .append(dateRange(item.startDate(), item.endDate())).append(' ')
                    .append(nullSafe(item.description())).append('\n');
        }
        for (ResumeContent.Experience item : content.experience()) {
            builder.append("实习/工作经历：")
                    .append(nullSafe(item.company())).append(' ')
                    .append(nullSafe(item.position())).append(' ')
                    .append(dateRange(item.startDate(), item.endDate())).append(' ')
                    .append(nullSafe(item.description())).append('\n');
        }
        for (ResumeContent.Project item : content.project()) {
            builder.append("项目经历：")
                    .append(nullSafe(item.projectName())).append(' ')
                    .append(nullSafe(item.role())).append(' ')
                    .append(dateRange(item.startDate(), item.endDate())).append(' ')
                    .append(nullSafe(item.description())).append('\n');
        }
        appendLine(builder, "自我评价", content.selfEvaluation());
        return builder.toString().trim();
    }

    private SectionBuckets splitSections(List<String> lines) {
        SectionBuckets buckets = new SectionBuckets();
        List<String> current = buckets.basic;
        for (String line : lines) {
            String headerKey = sectionKey(line);
            if (headerKey != null) {
                current = switch (headerKey) {
                    case "EDUCATION" -> buckets.education;
                    case "EXPERIENCE" -> buckets.experience;
                    case "PROJECT" -> buckets.project;
                    case "SKILL" -> buckets.skill;
                    case "SELF" -> buckets.selfEvaluation;
                    default -> buckets.other;
                };
                if (line.length() > headerKeyLength(line)) {
                    current.add(stripHeader(line));
                }
                continue;
            }
            current.add(line);
        }
        return buckets;
    }

    private String sectionKey(String line) {
        if (line.length() > 24) {
            return null;
        }
        String normalized = line.replace(":", "").replace("：", "").trim();
        if (matches(normalized, SECTION_EDUCATION)) {
            return "EDUCATION";
        }
        if (matches(normalized, SECTION_EXPERIENCE)) {
            return "EXPERIENCE";
        }
        if (matches(normalized, SECTION_PROJECT)) {
            return "PROJECT";
        }
        if (matches(normalized, SECTION_SKILL)) {
            return "SKILL";
        }
        if (matches(normalized, SECTION_SELF)) {
            return "SELF";
        }
        if (matches(normalized, SECTION_OTHER)) {
            return "OTHER";
        }
        return null;
    }

    private boolean matches(String line, List<String> keywords) {
        String compact = line.replaceAll("[\\s|｜丨【】\\[\\]（）()]", "");
        for (String keyword : keywords) {
            if (compact.equals(keyword) || (compact.length() <= keyword.length() + 4 && compact.contains(keyword))) {
                return true;
            }
        }
        return false;
    }

    private int headerKeyLength(String line) {
        return line.length();
    }

    private String stripHeader(String line) {
        return line.replaceFirst("^[【\\[（(]?[^：:]{2,12}[】\\])）]?[：:]", "").trim();
    }

    private ResumeContent.Basic parseBasic(List<String> lines, SectionBuckets buckets) {
        String joined = String.join("\n", lines);
        String email = firstMatch(EMAIL_PATTERN, joined);
        String phone = firstMatch(PHONE_PATTERN, joined);
        String name = detectName(buckets.basic, lines);
        String city = detectCity(joined);
        String jobIntention = detectJobIntention(lines);
        return new ResumeContent.Basic(name, phone, email, city, jobIntention);
    }

    private String detectName(List<String> basicLines, List<String> allLines) {
        Matcher labelMatcher = NAME_LABEL_PATTERN.matcher(String.join("\n", allLines));
        if (labelMatcher.find()) {
            return labelMatcher.group(1);
        }
        List<String> candidates = new ArrayList<>(basicLines);
        candidates.addAll(allLines.subList(0, Math.min(4, allLines.size())));
        for (String line : candidates) {
            String value = line.replaceAll("[\\s|｜丨]", "");
            if (value.length() >= 2 && value.length() <= 4
                    && value.matches("[\\u4e00-\\u9fa5]{2,4}")
                    && !containsAny(value, List.of("简历", "求职", "个人", "联系", "方式", "信息"))) {
                return value;
            }
        }
        return null;
    }

    private String detectCity(String text) {
        Pattern cityPattern = Pattern.compile("(?:现居|居住地|所在地|城市)[：:\\s]*([\\u4e00-\\u9fa5]{2,10})");
        Matcher matcher = cityPattern.matcher(text);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private String detectJobIntention(List<String> lines) {
        Pattern pattern = Pattern.compile("(?:求职意向|意向岗位|应聘岗位|目标岗位|求职岗位)[：:\\s]*([^\\n]{2,40})");
        for (String line : lines) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
        }
        return null;
    }

    private List<ResumeContent.Education> parseEducation(List<String> lines) {
        List<ResumeContent.Education> result = new ArrayList<>();
        List<List<String>> blocks = groupBlocks(lines, this::isEducationStart);
        if (blocks.isEmpty() && !lines.isEmpty()) {
            blocks = List.of(lines);
        }
        for (List<String> block : blocks) {
            String school = null;
            String major = null;
            String degree = null;
            String startDate = null;
            String endDate = null;
            StringBuilder description = new StringBuilder();
            for (String line : block) {
                Matcher range = DATE_RANGE_PATTERN.matcher(line);
                if (startDate == null && range.find()) {
                    startDate = normalizeDate(range.group(1));
                    endDate = normalizeDate(range.group(2));
                }
                String withoutDate = DATE_RANGE_PATTERN.matcher(line).replaceAll(" ");
                for (String token : tokens(withoutDate)) {
                    if (school == null && containsAny(token, SCHOOL_KEYWORDS)) {
                        school = stripSuffix(token);
                        continue;
                    }
                    if (degree == null && containsAny(token, DEGREE_KEYWORDS) && token.length() <= 6) {
                        degree = token;
                        continue;
                    }
                    if (major == null && isMajorToken(token)) {
                        major = token;
                        continue;
                    }
                    if (token.length() > 8) {
                        description.append(token).append(' ');
                    }
                }
            }
            if (school == null) {
                continue;
            }
            if (degree == null && school.contains("大学")) {
                degree = "本科";
            }
            result.add(new ResumeContent.Education(school, major, degree, startDate, endDate,
                    trimToNull(description.toString())));
            if (result.size() >= 3) {
                break;
            }
        }
        return result;
    }

    private List<ResumeContent.Experience> parseExperience(List<String> lines) {
        List<ResumeContent.Experience> result = new ArrayList<>();
        List<List<String>> blocks = groupBlocks(lines, this::isExperienceStart);
        if (blocks.isEmpty() && !lines.isEmpty()) {
            blocks = List.of(lines);
        }
        for (List<String> block : blocks) {
            String company = null;
            String position = null;
            String startDate = null;
            String endDate = null;
            StringBuilder description = new StringBuilder();
            for (String line : block) {
                Matcher range = DATE_RANGE_PATTERN.matcher(line);
                if (startDate == null && range.find()) {
                    startDate = normalizeDate(range.group(1));
                    endDate = normalizeDate(range.group(2));
                }
                String withoutDate = DATE_RANGE_PATTERN.matcher(line).replaceAll(" ");
                for (String token : tokens(withoutDate)) {
                    if (company == null && containsAny(token, COMPANY_KEYWORDS)) {
                        company = stripSuffix(token);
                        continue;
                    }
                    if (position == null && containsAny(token, POSITION_KEYWORDS) && token.length() <= 20) {
                        position = token;
                        continue;
                    }
                    if (token.length() > 8) {
                        description.append(token).append(' ');
                    }
                }
            }
            if (company == null) {
                continue;
            }
            result.add(new ResumeContent.Experience(company, position, startDate, endDate,
                    trimToNull(description.toString())));
            if (result.size() >= 4) {
                break;
            }
        }
        return result;
    }

    private List<ResumeContent.Project> parseProject(List<String> lines) {
        List<ResumeContent.Project> result = new ArrayList<>();
        List<List<String>> blocks = groupBlocks(lines, line -> line.contains("项目") && line.length() <= 40);
        if (blocks.isEmpty() && !lines.isEmpty()) {
            blocks = List.of(lines);
        }
        for (List<String> block : blocks) {
            String projectName = null;
            String role = null;
            String startDate = null;
            String endDate = null;
            StringBuilder description = new StringBuilder();
            for (String line : block) {
                Matcher range = DATE_RANGE_PATTERN.matcher(line);
                if (startDate == null && range.find()) {
                    startDate = normalizeDate(range.group(1));
                    endDate = normalizeDate(range.group(2));
                }
                String withoutDate = DATE_RANGE_PATTERN.matcher(line).replaceAll(" ");
                for (String token : tokens(withoutDate)) {
                    if (projectName == null && token.length() >= 2) {
                        projectName = token;
                        continue;
                    }
                    if (role == null && containsAny(token, ROLE_KEYWORDS) && token.length() <= 20) {
                        role = token;
                        continue;
                    }
                    if (token.length() > 6) {
                        description.append(token).append(' ');
                    }
                }
            }
            if (projectName == null) {
                continue;
            }
            result.add(new ResumeContent.Project(projectName, role, startDate, endDate,
                    trimToNull(description.toString())));
            if (result.size() >= 4) {
                break;
            }
        }
        return result;
    }

    private List<String> parseSkills(List<String> lines, String rawText) {
        Set<String> skills = new LinkedHashSet<>();
        for (String line : lines) {
            String cleaned = line.replaceAll("^(?:专业技能|技能特长|技能清单|技术栈|技能)[：:\\s]*", "");
            for (String token : cleaned.split("[,，、;；/|｜·]+")) {
                String value = token.trim().replaceAll("[：:]$", "");
                if (value.length() >= 2 && value.length() <= 20 && !value.matches("^[\\d.]+$")) {
                    skills.add(value);
                }
                if (skills.size() >= 20) {
                    break;
                }
            }
        }
        String lower = rawText.toLowerCase(Locale.ROOT);
        for (String keyword : SKILL_KEYWORDS) {
            String lowerKeyword = keyword.toLowerCase(Locale.ROOT);
            if (lower.contains(lowerKeyword) && skills.size() < 20) {
                skills.add(keyword);
            }
        }
        return List.copyOf(skills);
    }

    private List<List<String>> groupBlocks(List<String> lines, java.util.function.Predicate<String> isStart) {
        List<List<String>> blocks = new ArrayList<>();
        List<String> current = null;
        for (String line : lines) {
            if (isStart.test(line)) {
                if (current != null && !current.isEmpty()) {
                    blocks.add(current);
                }
                current = new ArrayList<>();
                current.add(line);
            } else if (current != null) {
                current.add(line);
            }
        }
        if (current != null && !current.isEmpty()) {
            blocks.add(current);
        }
        return blocks;
    }

    private boolean isEducationStart(String line) {
        return line.length() <= 40 && containsAny(line, List.of("大学", "学院", "学校"))
                && !line.contains("专业：");
    }

    private boolean isExperienceStart(String line) {
        if (line.length() > 40) {
            return false;
        }
        boolean company = containsAny(line, List.of("公司", "集团", "银行", "事务所", "研究院", "工作室", "医院", "中心", "科技"));
        boolean school = containsAny(line, List.of("大学", "学院", "学校"));
        return company && !school;
    }

    private List<String> tokens(String line) {
        return Arrays.stream(line.split("[\\s|｜丨/、,，·]+"))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .toList();
    }

    private boolean isMajorToken(String token) {
        return token.length() >= 2 && token.length() <= 24
                && !token.matches("^[\\d.\\-+%]+$")
                && !containsAny(token, List.of("主修", "课程", "绩点", "排名", "时间",
                "大学", "学院", "学校", "本科", "硕士", "博士", "专科"));
    }

    private String stripSuffix(String token) {
        return token.replaceAll("[（(].*?[)）]$", "").trim();
    }

    private String normalizeDate(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim()
                .replace("年", ".")
                .replace("月", "")
                .replace("/", ".")
                .replaceAll("\\.+", ".")
                .replaceAll("\\.$", "");
        if (normalized.startsWith("今") || normalized.startsWith("现在")) {
            return "至今";
        }
        return normalized;
    }

    private String dateRange(String start, String end) {
        if (start == null && end == null) {
            return "";
        }
        return (start == null ? "" : start) + " - " + (end == null ? "" : end);
    }

    private String firstMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group().trim() : null;
    }

    private boolean containsAny(String line, List<String> keywords) {
        for (String keyword : keywords) {
            if (line.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String joinLimited(List<String> lines, int limit) {
        String joined = String.join("\n", lines).trim();
        if (joined.length() > limit) {
            return joined.substring(0, limit);
        }
        return joined.isBlank() ? null : joined;
    }

    private String trimToNull(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.isEmpty() ? null : (trimmed.length() > 800 ? trimmed.substring(0, 800) : trimmed);
    }

    private void appendLine(StringBuilder builder, String label, String value) {
        if (value != null && !value.isBlank()) {
            builder.append(label).append("：").append(value).append('\n');
        }
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private static final class SectionBuckets {

        private final List<String> basic = new ArrayList<>();

        private final List<String> education = new ArrayList<>();

        private final List<String> experience = new ArrayList<>();

        private final List<String> project = new ArrayList<>();

        private final List<String> skill = new ArrayList<>();

        private final List<String> selfEvaluation = new ArrayList<>();

        private final List<String> other = new ArrayList<>();
    }
}