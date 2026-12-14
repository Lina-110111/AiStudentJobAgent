package com.campus.jobagent.modules.resume.dto;

import java.util.List;

/**
 * 简历结构化内容，保存到 resume_version.content_json，同时作为前端编辑表单的数据结构。
 * 所有字段使用小驼峰命名。
 */
public record ResumeContent(
        String templateCode,
        Basic basic,
        List<Education> education,
        List<Experience> experience,
        List<Project> project,
        List<String> skills,
        String selfEvaluation
) {

    public ResumeContent {
        education = education == null ? List.of() : List.copyOf(education);
        experience = experience == null ? List.of() : List.copyOf(experience);
        project = project == null ? List.of() : List.copyOf(project);
        skills = skills == null ? List.of() : List.copyOf(skills);
    }

    public static ResumeContent empty(String templateCode) {
        return new ResumeContent(templateCode, null, List.of(), List.of(), List.of(), List.of(), null);
    }

    public record Basic(
            String name,
            String phone,
            String email,
            String city,
            String jobIntention
    ) {
    }

    public record Education(
            String school,
            String major,
            String degree,
            String startDate,
            String endDate,
            String description
    ) {
    }

    public record Experience(
            String company,
            String position,
            String startDate,
            String endDate,
            String description
    ) {
    }

    public record Project(
            String projectName,
            String role,
            String startDate,
            String endDate,
            String description
    ) {
    }
}