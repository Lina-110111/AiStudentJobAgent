package com.campus.jobagent.modules.internship.vo;

public record InternshipActionResultView(
        Long id,
        String status,
        String currentNodeCode,
        String currentNodeName,
        String workflowStatus
) {
}
