package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.core.search.HitsMetadata;
import com.campus.jobagent.modules.search.document.JobPostDocument;
import com.campus.jobagent.modules.search.dto.JobSearchQuery;
import com.campus.jobagent.modules.search.vo.JobSearchHitView;
import com.campus.jobagent.modules.search.vo.SearchPageResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobSearchServiceTest {

    @Mock
    private ElasticsearchClient client;

    @Mock
    private SearchResponse<JobPostDocument> response;

    @Mock
    private HitsMetadata<JobPostDocument> searchHits;

    @Mock
    private Hit<JobPostDocument> hit;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldMapHitAndReturnLastSortWhenPageFull() throws Exception {
        JobPostDocument doc = new JobPostDocument(7L, "Java 后端开发", "实习", "北京", "本科",
                200.0, 400.0, "岗位描述", "任职要求", "PUBLISHED", 1L, "演示科技",
                null, 1000L, 2000L);
        when(hit.source()).thenReturn(doc);
        when(hit.score()).thenReturn(1.5);
        when(hit.sort()).thenReturn(List.of(FieldValue.of(1.5), FieldValue.of(7L)));
        when(hit.highlight()).thenReturn(Map.of("jobName", List.of("<em>Java</em> 后端开发")));
        when(searchHits.hits()).thenReturn(List.of(hit));
        when(searchHits.total()).thenReturn(null);
        when(response.hits()).thenReturn(searchHits);
        when(client.search(any(SearchRequest.class), eq(JobPostDocument.class))).thenReturn(response);

        JobSearchService service = new JobSearchService(client, objectMapper);
        SearchPageResult<JobSearchHitView> result = service.search(
                new JobSearchQuery("Java 后端", "北京", null, null, 1, 1, null));

        assertEquals(1, result.records().size());
        JobSearchHitView view = result.records().get(0);
        assertEquals(7L, view.id());
        assertEquals("Java 后端开发", view.jobName());
        assertEquals(1.5, view.score());
        assertNotNull(view.highlight());
        // 本页条数等于 size，应返回 lastSort 供下一页 search_after 使用
        assertNotNull(result.lastSort());
        assertEquals(2, result.lastSort().size());

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(client).search(captor.capture(), eq(JobPostDocument.class));
        SearchRequest request = captor.getValue();
        assertEquals(2, request.sort().size()); // 相关性分 + id（稳定排序，search_after 必需）
        assertEquals(0, request.from());
        // 未提供 searchAfter 时不应携带该参数（getter 返回空安全列表，序列化时会被省略）
        assertTrue(request.searchAfter().isEmpty());
    }

    @Test
    void shouldUseSearchAfterAndSkipFromForDeepPaging() throws Exception {
        when(client.search(any(SearchRequest.class), eq(JobPostDocument.class))).thenReturn(response);
        when(response.hits()).thenReturn(searchHits);
        when(searchHits.hits()).thenReturn(List.of());

        JobSearchService service = new JobSearchService(client, objectMapper);
        service.search(new JobSearchQuery("x", null, null, null, 2, 10, "[1.5,7]"));

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(client).search(captor.capture(), eq(JobPostDocument.class));
        SearchRequest request = captor.getValue();
        assertNotNull(request.searchAfter());
        assertEquals(2, request.searchAfter().size());
        assertNull(request.from()); // 深分页不再使用 from
    }
}
