package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 岗位匹配规则引擎单元测试，不依赖数据库。
 */
class JobMatchServiceTest {

    private final JobMatchService jobMatchService = new JobMatchService();

    @Test
    void shouldMatchHighScoreWhenProfileFitsJob() {
        StudentProfile profile = new StudentProfile();
        profile.setSkills("Java, Spring Boot, MySQL");
        profile.setEducation("本科");
        profile.setJobIntention("Java后端开发");

        JobPost job = new JobPost();
        job.setJobName("Java后端开发实习生");
        job.setEducationRequirement("本科");
        job.setRequirements("熟悉 Java 与 Spring Boot，了解 MySQL 数据库。");

        JobMatchService.MatchOutcome outcome = jobMatchService.analyze(profile, job);

        assertEquals(0, new BigDecimal("100").compareTo(outcome.matchScore()));
        assertFalse(outcome.matchReasons().isEmpty());
        assertEquals(JobMatchService.SOURCE_TYPE.name(), "RULE");
    }

    @Test
    void shouldReturnZeroWhenProfileMissing() {
        JobPost job = new JobPost();
        job.setJobName("前端开发实习生");

        JobMatchService.MatchOutcome outcome = jobMatchService.analyze(null, job);

        assertEquals(0, BigDecimal.ZERO.compareTo(outcome.matchScore()));
        assertTrue(outcome.matchReasons().get(0).contains("未找到学生档案"));
        assertFalse(outcome.improvementSuggestions().isEmpty());
    }

    @Test
    void shouldGiveLowScoreWhenEducationAndSkillsDoNotMatch() {
        StudentProfile profile = new StudentProfile();
        profile.setSkills("美术设计");
        profile.setEducation("大专");
        profile.setJobIntention("");

        JobPost job = new JobPost();
        job.setJobName("数据分析实习生");
        job.setEducationRequirement("硕士");
        job.setRequirements("熟悉 SQL 与 Python，具备统计分析能力。");

        JobMatchService.MatchOutcome outcome = jobMatchService.analyze(profile, job);

        assertTrue(outcome.matchScore().compareTo(new BigDecimal("50")) < 0);
        assertTrue(outcome.improvementSuggestions().stream()
                .anyMatch(text -> text.contains("学历") || text.contains("技能")));
    }
}
