package com.campus.jobagent.modules.behavior.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 一次推荐请求的完整结果：策略、批次、兴趣摘要与岗位列表。
 * strategy=PERSONALIZED 表示行为特征匹配；POPULAR 表示行为不足时的热门兜底。
 */
public record RecommendationResultView(
        String strategy,
        String batchNo,
        LocalDateTime generatedAt,
        int featureDimensions,
        List<String> topInterests,
        List<JobRecommendationView> items
) {
}
