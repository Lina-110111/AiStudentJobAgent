package com.campus.jobagent.modules.policy.vo;

import java.time.LocalDateTime;
import java.util.List;

public record PolicyQaRecordView(
        Long id,
        String conversationId,
        String question,
        String answer,
        String sourceType,
        String modelName,
        LocalDateTime createdAt,
        List<PolicyCitationView> citations
) {

    public PolicyQaRecordView {
        citations = citations == null ? List.of() : List.copyOf(citations);
    }
}
