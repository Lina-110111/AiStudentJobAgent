package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.core.search.HitsMetadata;
import com.campus.jobagent.modules.search.document.PolicyDocument;
import com.campus.jobagent.modules.search.dto.PolicySearchQuery;
import com.campus.jobagent.modules.search.vo.PolicySearchHitView;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PolicySearchServiceTest {

    @Mock
    private ElasticsearchClient client;

    @Mock
    private SearchResponse<PolicyDocument> response;

    @Mock
    private HitsMetadata<PolicyDocument> searchHits;

    @Mock
    private Hit<PolicyDocument> hit;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldMapPolicyHitWithHighlight() throws Exception {
        PolicyDocument doc = new PolicyDocument(3L, "就业补贴政策", "人力资源和社会保障局",
                1_700_000_000_000L, "符合条件的毕业生可申领就业补贴", "https://example.gov/p/3",
                "PUBLISHED", "GOV", 5L, 1000L, 2000L);
        when(hit.source()).thenReturn(doc);
        when(hit.score()).thenReturn(2.0);
        when(hit.sort()).thenReturn(List.of(FieldValue.of(2.0), FieldValue.of(3L)));
        when(hit.highlight()).thenReturn(Map.of("title", List.of("<em>就业补贴</em>政策")));
        when(searchHits.hits()).thenReturn(List.of(hit));
        when(searchHits.total()).thenReturn(null);
        when(response.hits()).thenReturn(searchHits);
        when(client.search(any(SearchRequest.class), eq(PolicyDocument.class))).thenReturn(response);

        PolicySearchService service = new PolicySearchService(client, objectMapper);
        SearchPageResult<PolicySearchHitView> result = service.search(
                new PolicySearchQuery("就业补贴", 5L, null, 1, 1, null));

        assertEquals(1, result.records().size());
        PolicySearchHitView view = result.records().get(0);
        assertEquals(3L, view.id());
        assertEquals("就业补贴政策", view.title());
        assertEquals(5L, view.categoryId());
        assertNotNull(view.highlight());
        assertNotNull(result.lastSort());

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(client).search(captor.capture(), eq(PolicyDocument.class));
        assertEquals(2, captor.getValue().sort().size());
    }
}
