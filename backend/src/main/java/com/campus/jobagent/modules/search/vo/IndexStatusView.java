package com.campus.jobagent.modules.search.vo;

public record IndexStatusView(
        String index,
        boolean exists,
        long documentCount
) {
}
