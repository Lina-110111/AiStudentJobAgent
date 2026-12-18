package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.List;

/**
 * 索引生命周期管理：启动时按 mapping JSON 创建索引（幂等），提供存在性/文档数查询与重建。
 * 所有方法对 ES 不可用做容错，保证应用在没有 ES 时也能启动。
 */
@Component
public class SearchIndexManager {

    public static final String INDEX_JOB = "job_post";
    public static final String INDEX_POLICY = "policy";

    private static final Logger log = LoggerFactory.getLogger(SearchIndexManager.class);
    private static final List<String> INDICES = List.of(INDEX_JOB, INDEX_POLICY);

    private final ElasticsearchClient client;

    public SearchIndexManager(ElasticsearchClient client) {
        this.client = client;
    }

    @PostConstruct
    public void ensureIndicesOnStartup() {
        for (String index : INDICES) {
            try {
                ensureIndex(index);
            } catch (Exception ex) {
                log.warn("启动时创建索引 {} 失败（ES 可能未就绪），可稍后调用重建接口：{}", index, ex.getMessage());
            }
        }
    }

    public void ensureIndex(String index) throws Exception {
        if (client.indices().exists(e -> e.index(index)).value()) {
            return;
        }
        String resource = mappingResource(index);
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("索引映射资源不存在: " + resource);
            }
            client.indices().create(c -> c.index(index).withJson(in));
            log.info("已创建全文检索索引 {}（IK 中文分词 mapping）", index);
        }
    }

    public boolean exists(String index) {
        try {
            return client.indices().exists(e -> e.index(index)).value();
        } catch (Exception ex) {
            return false;
        }
    }

    public long docCount(String index) {
        try {
            return client.count(c -> c.index(index)).count();
        } catch (Exception ex) {
            return 0L;
        }
    }

    public void recreate(String index) throws Exception {
        if (exists(index)) {
            client.indices().delete(d -> d.index(index));
        }
        ensureIndex(index);
    }

    private String mappingResource(String index) {
        return switch (index) {
            case INDEX_JOB -> "/es-mapping/job-post.json";
            case INDEX_POLICY -> "/es-mapping/policy.json";
            default -> throw new IllegalArgumentException("未知索引: " + index);
        };
    }
}
