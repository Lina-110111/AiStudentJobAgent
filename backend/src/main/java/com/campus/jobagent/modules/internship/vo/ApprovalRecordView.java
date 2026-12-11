package com.campus.jobagent.modules.internship.vo;

import java.time.LocalDateTime;

public record ApprovalRecordView(
        String nodeCode,
        String nodeName,
        String approverName,
        String action,
        String comment,
        LocalDateTime createdAt
) {
}
