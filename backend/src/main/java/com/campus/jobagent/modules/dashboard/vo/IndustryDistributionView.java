package com.campus.jobagent.modules.dashboard.vo;

import java.util.List;

public record IndustryDistributionView(
        List<DistributionItemView> items,
        String dataMode,
        boolean demoData
) {

    public IndustryDistributionView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
