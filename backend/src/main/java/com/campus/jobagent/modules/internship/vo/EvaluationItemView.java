package com.campus.jobagent.modules.internship.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EvaluationItemView(
        String evaluatorType,
        String evaluatorName,
        BigDecimal score,
        String comment,
        LocalDateTime createdAt
) {
}
