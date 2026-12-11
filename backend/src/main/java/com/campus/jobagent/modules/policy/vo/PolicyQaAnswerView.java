package com.campus.jobagent.modules.policy.vo;

import java.util.List;

public record PolicyQaAnswerView(
        Long qaRecordId,
        String conversationId,
        String question,
        String answer,
        String sourceType,
        String modelName,
        boolean answered,
        String notice,
        List<PolicyCitationView> citations
) {

    public PolicyQaAnswerView {
        citations = citations == null ? List.of() : List.copyOf(citations);
    }
}
