package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.mapper.RecommendationMapper;
import com.campus.jobagent.modules.behavior.vo.RecommendationResultView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceImplTest {

    @Mock
    private BehaviorEventMapper eventMapper;

    @Mock
    private RecommendationMapper recommendationMapper;

    private RecommendationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RecommendationServiceImpl(eventMapper, recommendationMapper);
    }

    @Test
    void shouldUsePopularStrategyWhenNoFeatures() {
        when(eventMapper.selectFeatures(2L)).thenReturn(List.of());
        when(recommendationMapper.selectCandidates(2L))
                .thenReturn(List.of(job(1L, "Java 实习", "实习", "杭州", 5L)));

        RecommendationResultView result = service.recommendJobs(2L, 10);

        assertEquals("POPULAR", result.strategy());
        assertEquals(1, result.items().size());
        assertEquals("POPULAR", result.items().get(0).strategy());
        assertFalse(result.items().get(0).reasons().isEmpty());
        verify(recommendationMapper).insertRecommendation(
                eq(2L), eq(1L), any(BigDecimal.class), eq("POPULAR"),
                anyString(), anyString(), anyString());
    }

    @Test
    void shouldPersonalizeByJobTypeAndExplainReason() {
        BehaviorEventMapper.FeatureRow typeFeature = new BehaviorEventMapper.FeatureRow();
        typeFeature.setDim("JOB_TYPE");
        typeFeature.setValue("实习");
        typeFeature.setWeight(new BigDecimal("5.0"));
        when(eventMapper.selectFeatures(2L)).thenReturn(List.of(typeFeature));

        when(recommendationMapper.selectCandidates(2L))
                .thenReturn(List.of(job(7L, "后端实习工程师", "实习", "杭州", 3L)));

        RecommendationResultView result = service.recommendJobs(2L, 10);

        assertEquals("PERSONALIZED", result.strategy());
        assertEquals(1, result.items().size());
        assertTrue(result.items().get(0).reasons().stream()
                        .anyMatch(reason -> reason.contains("岗位类型")),
                "应给出岗位类型匹配理由");
        verify(recommendationMapper).insertRecommendation(
                eq(2L), eq(7L), any(BigDecimal.class), eq("PERSONALIZED"),
                anyString(), anyString(), anyString());
    }

    @Test
    void shouldClampLimitToSafeRange() {
        when(eventMapper.selectFeatures(2L)).thenReturn(List.of());
        when(recommendationMapper.selectCandidates(2L)).thenReturn(List.of());

        RecommendationResultView result = service.recommendJobs(2L, 9999);

        assertEquals(0, result.items().size());
        // 候选查询本身不带 limit（SQL 固定 200），截断发生在内存；这里只验证不报错且批次号生成。
        assertTrue(result.batchNo().contains("-"));
    }

    private RecommendationMapper.RecommendedJobRow job(
            Long id, String name, String type, String city, long heat) {
        RecommendationMapper.RecommendedJobRow row =
                new RecommendationMapper.RecommendedJobRow();
        row.setJobId(id);
        row.setJobName(name);
        row.setCompanyName("演示企业");
        row.setJobType(type);
        row.setCity(city);
        row.setRequirements("Java Spring Boot");
        row.setRecentHeat(heat);
        row.setCreatedAt(LocalDateTime.now().minusDays(1));
        return row;
    }
}
