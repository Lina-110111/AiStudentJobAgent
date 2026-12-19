package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.mapper.RecommendationMapper;
import com.campus.jobagent.modules.behavior.vo.JobRecommendationView;
import com.campus.jobagent.modules.behavior.vo.RecommendationResultView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RecommendationServiceImpl implements RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationServiceImpl.class);

    private static final String STRATEGY_PERSONALIZED = "PERSONALIZED";
    private static final String STRATEGY_POPULAR = "POPULAR";

    private static final DateTimeFormatter BATCH_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final BehaviorEventMapper eventMapper;
    private final RecommendationMapper recommendationMapper;

    public RecommendationServiceImpl(BehaviorEventMapper eventMapper,
                                     RecommendationMapper recommendationMapper) {
        this.eventMapper = eventMapper;
        this.recommendationMapper = recommendationMapper;
    }

    @Override
    @Transactional
    public RecommendationResultView recommendJobs(Long userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? 10 : limit, 50));

        List<BehaviorEventMapper.FeatureRow> features = eventMapper.selectFeatures(userId);
        Map<String, FeatureWeight> weights = buildWeights(features);
        List<String> topInterests = features.stream()
                .sorted(Comparator.comparing(BehaviorEventMapper.FeatureRow::getWeight,
                        Comparator.nullsFirst(BigDecimal::compareTo)).reversed())
                .limit(6)
                .map(row -> dimLabel(row.getDim()) + "：" + row.getValue())
                .toList();

        List<RecommendationMapper.RecommendedJobRow> jobs =
                recommendationMapper.selectCandidates(userId);

        long maxHeat = jobs.stream()
                .mapToLong(row -> row.getRecentHeat() == null ? 0L : row.getRecentHeat())
                .max().orElse(1L);
        if (maxHeat <= 0) {
            maxHeat = 1L;
        }

        boolean hasFeatures = !weights.isEmpty();
        List<ScoredJob> scored = new ArrayList<>();
        boolean anyMatch = false;

        for (RecommendationMapper.RecommendedJobRow job : jobs) {
            double typeNorm = norm(weights.get("JOB_TYPE"), job.getJobType());
            double cityNorm = norm(weights.get("CITY"), job.getCity());
            KeywordMatch keywordMatch = matchKeyword(weights.get("KEYWORD"), job);
            double heatNorm = heatNorm(job, maxHeat);
            double freshNorm = freshness(job.getCreatedAt());

            double matching = 100.0 * (0.45 * typeNorm + 0.25 * cityNorm
                    + 0.20 * keywordMatch.score() + 0.10 * heatNorm);
            boolean matched = typeNorm > 0 || cityNorm > 0 || keywordMatch.matched();
            anyMatch = anyMatch || matched;

            scored.add(new ScoredJob(job, typeNorm, cityNorm, keywordMatch,
                    heatNorm, freshNorm, matching, matched));
        }

        boolean personalized = hasFeatures && anyMatch;
        String strategy = personalized ? STRATEGY_PERSONALIZED : STRATEGY_POPULAR;
        String batchNo = BATCH_TIME.format(LocalDateTime.now()) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String featureSummaryJson = toJson(topInterests);

        List<ScoredJob> ordered = scored.stream()
                .sorted(Comparator.comparingDouble((ScoredJob item) ->
                        personalized ? item.personalizedScore()
                                : popularScore(item))
                        .reversed()
                        .thenComparing(item -> item.job().getJobId(), Comparator.reverseOrder()))
                .limit(safeLimit)
                .toList();

        List<JobRecommendationView> items = new ArrayList<>();
        for (ScoredJob item : ordered) {
            BigDecimal score = BigDecimal.valueOf(
                    personalized ? item.personalizedScore() : popularScore(item))
                    .setScale(2, RoundingMode.HALF_UP);
            List<String> reasons = buildReasons(item, personalized);
            String reasonsJson = toJson(reasons);

            recommendationMapper.insertRecommendation(
                    userId, item.job().getJobId(), score, strategy,
                    reasonsJson, featureSummaryJson, batchNo);

            RecommendationMapper.RecommendedJobRow job = item.job();
            items.add(new JobRecommendationView(
                    job.getJobId(),
                    job.getJobName(),
                    job.getCompanyName(),
                    job.getCity(),
                    job.getJobType(),
                    job.getEducationRequirement(),
                    job.getSalaryMin(),
                    job.getSalaryMax(),
                    score,
                    strategy,
                    reasons));
        }

        return new RecommendationResultView(
                strategy,
                batchNo,
                LocalDateTime.now(),
                weights.size(),
                topInterests,
                items);
    }

    private Map<String, FeatureWeight> buildWeights(
            List<BehaviorEventMapper.FeatureRow> rows) {
        Map<String, FeatureWeight> result = new HashMap<>();
        Map<String, Double> maxByDim = new HashMap<>();
        for (BehaviorEventMapper.FeatureRow row : rows) {
            double value = row.getWeight() == null ? 0.0 : row.getWeight().doubleValue();
            maxByDim.merge(row.getDim(), value, Math::max);
            result.computeIfAbsent(row.getDim(), key -> new FeatureWeight())
                    .values.put(row.getValue() == null ? "" : row.getValue().trim().toLowerCase(),
                            value);
        }
        result.forEach((dim, feature) -> feature.max = maxByDim.getOrDefault(dim, 1.0));
        return result;
    }

    private double norm(FeatureWeight feature, String actualValue) {
        if (feature == null || actualValue == null || actualValue.isBlank()) {
            return 0.0;
        }
        double weight = feature.values.getOrDefault(actualValue.trim().toLowerCase(), 0.0);
        return feature.max <= 0 ? 0.0 : Math.min(1.0, weight / feature.max);
    }

    private KeywordMatch matchKeyword(FeatureWeight feature,
                                       RecommendationMapper.RecommendedJobRow job) {
        if (feature == null) {
            return new KeywordMatch(0.0, List.of());
        }
        String haystack = ((job.getJobName() == null ? "" : job.getJobName())
                + " " + (job.getRequirements() == null ? "" : job.getRequirements()))
                .toLowerCase();
        double best = 0.0;
        List<String> hitKeywords = new ArrayList<>();
        for (Map.Entry<String, Double> entry : feature.values.entrySet()) {
            String keyword = entry.getKey();
            if (!keyword.isBlank() && haystack.contains(keyword)) {
                hitKeywords.add(keyword);
                best = Math.max(best, feature.max <= 0 ? 0.0
                        : Math.min(1.0, entry.getValue() / feature.max));
            }
        }
        return new KeywordMatch(best, hitKeywords.stream().limit(2).toList());
    }

    private double heatNorm(RecommendationMapper.RecommendedJobRow job, long maxHeat) {
        long heat = job.getRecentHeat() == null ? 0L : job.getRecentHeat();
        // log 压缩头部岗位热度差距，避免单一爆款完全主导。
        return Math.min(1.0, Math.log1p(heat) / Math.log1p(maxHeat));
    }

    private double freshness(LocalDateTime createdAt) {
        if (createdAt == null) {
            return 0.3;
        }
        long ageDays = Math.max(0, Duration.between(createdAt, LocalDateTime.now()).toDays());
        return Math.max(0.0, 1.0 - ageDays / 30.0);
    }

    private double popularScore(ScoredJob item) {
        return 100.0 * (0.8 * item.heatNorm() + 0.2 * item.freshNorm());
    }

    private List<String> buildReasons(ScoredJob item, boolean personalized) {
        RecommendationMapper.RecommendedJobRow job = item.job();
        List<String> reasons = new ArrayList<>();
        if (personalized) {
            if (item.typeNorm() > 0) {
                reasons.add("匹配你近期关注的岗位类型「" + job.getJobType() + "」");
            }
            if (item.cityNorm() > 0) {
                reasons.add("岗位位于你关注的城市「" + job.getCity() + "」");
            }
            if (!item.keywordMatch().hitKeywords().isEmpty()) {
                reasons.add("与你搜索过的「"
                        + String.join("、", item.keywordMatch().hitKeywords()) + "」相关");
            }
        }
        long heat = job.getRecentHeat() == null ? 0L : job.getRecentHeat();
        if (heat > 0) {
            reasons.add("近 7 天有 " + heat + " 次浏览或投递，热度较高");
        }
        if (item.freshNorm() >= 0.9) {
            reasons.add("近期新发布岗位");
        }
        if (reasons.isEmpty()) {
            reasons.add(personalized ? "综合你的近期行为推荐" : "行为数据较少，按近期热门岗位兜底推荐");
        }
        return reasons.stream().limit(3).toList();
    }

    private String dimLabel(String dim) {
        return switch (dim) {
            case "JOB_TYPE" -> "岗位类型";
            case "CITY" -> "城市";
            case "KEYWORD" -> "搜索关键词";
            default -> dim;
        };
    }

    private String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            log.warn("推荐理由序列化失败: {}", ex.getMessage());
            return "[]";
        }
    }

    private static final class FeatureWeight {
        private final Map<String, Double> values = new HashMap<>();
        private double max = 1.0;
    }

    private record KeywordMatch(double score, List<String> hitKeywords) {
        boolean matched() {
            return score > 0 || !hitKeywords.isEmpty();
        }
    }

    private record ScoredJob(
            RecommendationMapper.RecommendedJobRow job,
            double typeNorm,
            double cityNorm,
            KeywordMatch keywordMatch,
            double heatNorm,
            double freshNorm,
            double personalizedScore,
            boolean matched) {
    }
}
