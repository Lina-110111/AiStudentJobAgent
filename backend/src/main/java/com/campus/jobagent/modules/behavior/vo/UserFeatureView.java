package com.campus.jobagent.modules.behavior.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户实时兴趣特征项。
 */
public record UserFeatureView(
        String dim,
        String value,
        BigDecimal weight,
        Integer eventCount,
        LocalDateTime lastEventTime
) {
}
