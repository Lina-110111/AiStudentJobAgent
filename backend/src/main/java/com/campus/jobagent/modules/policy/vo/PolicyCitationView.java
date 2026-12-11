package com.campus.jobagent.modules.policy.vo;

import java.time.LocalDate;

public record PolicyCitationView(
        Long policyId,
        String title,
        String issuingDepartment,
        LocalDate publishDate,
        String sourceUrl,
        Integer chunkNo,
        String snippet
) {
}
