package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.modules.resume.dto.ResumeContent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResumeStructureParserTest {

    private final ResumeStructureParser parser = new ResumeStructureParser();

    private static final String SAMPLE = """
            张小明
            电话：13800138000  邮箱：zhangxiaoming@example.com
            求职意向：Java 后端开发实习生
            教育背景
            2023.09 - 2027.06  四川师范大学  计算机科学与技术  本科
            主修课程：数据结构、数据库原理、计算机网络
            专业技能
            Java、Spring Boot、MySQL、Redis、Git
            项目经历
            校园二手交易平台  后端负责人
            2025.03 - 2025.06
            负责订单模块接口开发，接口平均响应时间降低 40%
            自我评价
            具备扎实的 Java 基础，习惯写单元测试，愿意在团队中承担更多责任。
            """;

    @Test
    void shouldParseBasicContactAndIntention() {
        ResumeContent content = parser.parse(SAMPLE);

        assertNotNull(content.basic());
        assertEquals("张小明", content.basic().name());
        assertEquals("13800138000", content.basic().phone());
        assertEquals("zhangxiaoming@example.com", content.basic().email());
        assertEquals("Java 后端开发实习生", content.basic().jobIntention());
    }

    @Test
    void shouldParseEducationProjectAndSkills() {
        ResumeContent content = parser.parse(SAMPLE);

        assertEquals(1, content.education().size());
        ResumeContent.Education education = content.education().get(0);
        assertEquals("四川师范大学", education.school());
        assertEquals("计算机科学与技术", education.major());
        assertEquals("本科", education.degree());
        assertEquals("2023.09", education.startDate());
        assertEquals("2027.06", education.endDate());

        assertEquals(1, content.project().size());
        assertEquals("校园二手交易平台", content.project().get(0).projectName());
        assertEquals("后端负责人", content.project().get(0).role());

        assertTrue(content.skills().contains("Java"));
        assertTrue(content.skills().contains("Spring Boot"));
        assertNotNull(content.selfEvaluation());
        assertTrue(content.selfEvaluation().contains("Java"));
    }

    @Test
    void shouldReturnEmptyContentForBlankText() {
        ResumeContent content = parser.parse("   ");

        assertTrue(content.education().isEmpty());
        assertTrue(content.experience().isEmpty());
        assertTrue(content.project().isEmpty());
        assertTrue(content.skills().isEmpty());
        assertFalse(parser.renderContentText(content).contains("姓名"));
    }

    @Test
    void shouldRenderContentTextForDiagnosisPrompt() {
        String text = parser.renderContentText(parser.parse(SAMPLE));

        assertTrue(text.contains("姓名：张小明"));
        assertTrue(text.contains("求职意向：Java 后端开发实习生"));
        assertTrue(text.contains("项目经历：校园二手交易平台"));
    }
}