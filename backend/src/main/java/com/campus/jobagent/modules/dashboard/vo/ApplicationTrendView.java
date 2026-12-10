package com.campus.jobagent.modules.dashboard.vo;

import java.util.List;

public record ApplicationTrendView(
        String metric,
        List<TrendPointView> points,
        String dataMode,
        boolean demoData,
        String notice
) {

    public ApplicationTrendView {
        points = points == null ? List.of() : List.copyOf(points);
    }
}
