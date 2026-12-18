package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.campus.jobagent.modules.search.document.PolicyDocument;
import com.campus.jobagent.modules.search.dto.PolicySearchQuery;
import com.campus.jobagent.modules.search.support.SearchSortCodec;
import com.campus.jobagent.modules.search.vo.PolicySearchHitView;
import com.campus.jobagent.modules.search.vo.SearchPageResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 政策中文全文检索：IK 分词 + 标题加权相关性排序 + 高亮 + search_after 深分页。
 */
@Service
public class PolicySearchService {

    private static final int MAX_SIZE = 50;

    private final ElasticsearchClient client;
    private final ObjectMapper objectMapper;

    public PolicySearchService(ElasticsearchClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    public SearchPageResult<PolicySearchHitView> search(PolicySearchQuery query) {
        int page = query.page() == null || query.page() < 1 ? 1 : query.page();
        int size = query.size() == null || query.size() < 1 ? 10 : Math.min(query.size(), MAX_SIZE);
        var searchAfter = SearchSortCodec.parseSearchAfter(objectMapper, query.searchAfter());

        SearchRequest.Builder srb = new SearchRequest.Builder()
                .index(SearchIndexManager.INDEX_POLICY)
                .query(buildQuery(query))
                .sort(s -> s.score(sc -> sc.order(SortOrder.Desc)))
                .sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)))
                .trackTotalHits(t -> t.enabled(true))
                .highlight(h -> h
                        .preTags("<em>").postTags("</em>")
                        .fields("title", f -> f)
                        .fields("content", f -> f))
                .size(size);
        if (searchAfter != null) {
            srb.searchAfter(searchAfter);
        } else {
            srb.from((page - 1) * size);
        }

        SearchResponse<PolicyDocument> resp;
        try {
            resp = client.search(srb.build(), PolicyDocument.class);
        } catch (Exception ex) {
            throw new IllegalStateException("政策全文检索失败: " + ex.getMessage(), ex);
        }

        List<PolicySearchHitView> records = new ArrayList<>();
        List<Object> lastSort = null;
        List<Hit<PolicyDocument>> hits = resp.hits().hits();
        for (Hit<PolicyDocument> hit : hits) {
            PolicyDocument doc = hit.source();
            if (doc == null) {
                continue;
            }
            records.add(new PolicySearchHitView(
                    doc.id(), doc.title(), doc.issuingDepartment(), doc.publishDate(),
                    doc.sourceUrl(), doc.status(), doc.categoryId(), doc.createdAt(),
                    hit.score(), hit.highlight()));
            lastSort = SearchSortCodec.toRaw(hit.sort());
        }
        long total = resp.hits().total() == null ? records.size() : resp.hits().total().value();
        return new SearchPageResult<>(records, total, page, size, hits.size() < size ? null : lastSort);
    }

    private Query buildQuery(PolicySearchQuery query) {
        List<Query> must = new ArrayList<>();
        List<Query> filter = new ArrayList<>();
        if (StringUtils.hasText(query.keyword())) {
            must.add(Query.of(q -> q.multiMatch(m -> m
                    .query(query.keyword().trim())
                    .fields("title^3", "content", "issuingDepartment")
                    .type(TextQueryType.BestFields)
                    .operator(Operator.Or))));
        }
        String status = StringUtils.hasText(query.status()) ? query.status() : "PUBLISHED";
        filter.add(Query.of(q -> q.term(t -> t.field("status").value(FieldValue.of(status)))));
        if (query.categoryId() != null) {
            filter.add(Query.of(q -> q.term(t -> t.field("categoryId").value(FieldValue.of(query.categoryId())))));
        }
        return Query.of(q -> q.bool(b -> b.must(must).filter(filter)));
    }
}
