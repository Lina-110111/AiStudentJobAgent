package com.campus.jobagent.modules.resume.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 简历在线编辑请求。字段与 resume_version.content_json 的结构保持一致，
 * JSON 字段全部使用小驼峰命名。
 */
public record ResumeContentRequest(

        @NotBlank(message = "简历标题不能为空")
        @Size(max = 100, message = "简历标题不能超过 100 个字符")
        String title,

        @Size(max = 20, message = "模板编码不合法")
        String templateCode,

        @Valid
        ResumeContent.Basic basic,

        @Valid
        List<ResumeContent.Education> education,

        @Valid
        List<ResumeContent.Experience> experience,

        @Valid
        List<ResumeContent.Project> project,

        List<@Size(max = 50, message = "单个技能不能超过 50 个字符") String> skills,

        @Size(max = 1000, message = "自我评价不能超过 1000 个字符")
        String selfEvaluation
) {

    public ResumeContent toContent() {
        return new ResumeContent(templateCode, basic, education, experience, project, skills, selfEvaluation);
    }
}