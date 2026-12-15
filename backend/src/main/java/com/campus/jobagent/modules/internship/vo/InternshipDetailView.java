package com.campus.jobagent.modules.internship.vo;

import java.time.LocalDate;
import java.util.List;

public record InternshipDetailView(
        Long id,
        Long studentId,
        String studentName,
        String studentNo,
        String collegeName,
        String className,
        String companyName,
        String positionName,
        String mentorName,
        String counselorName,
        LocalDate startDate,
        LocalDate endDate,
        String description,
        String status,
        String workflowStatus,
        WorkflowNodeView currentNode,
        List<ApprovalRecordView> timeline,
        InternshipActionsView actions,
        long logCount,
        EvaluationSummaryView evaluation,
        Long companyId,
        Long jobId
) {
}
