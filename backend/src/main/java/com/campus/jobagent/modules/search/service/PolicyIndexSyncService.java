package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.modules.policy.entity.EmploymentPolicy;
import com.campus.jobagent.modules.policy.mapper.EmploymentPolicyMapper;
import com.campus.jobagent.modules.search.document.PolicyDocument;
import com.campus.jobagent.modules.search.mapper.PolicySearchMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 政策索引与 DB 一致性：不改动政策模块代码，改为每 60s 按 updated_at 水位增量拉取变更
 * （含已逻辑删除记录，用于从 ES 移除），实现最终一致；另提供 rebuild 全量重建兜底。
 */
@Service
public class PolicyIndexSyncService {

    private static final Logger log = LoggerFactory.getLogger(PolicyIndexSyncService.class);
    private static final int BULK_SIZE = 200;
    private static final int FETCH_LIMIT = 500;

    private final ElasticsearchClient client;
    private final EmploymentPolicyMapper policyMapper;
    private final PolicySearchMapper policySearchMapper;
    private final SearchIndexManager indexManager;

    private volatile LocalDateTime watermark = LocalDateTime.of(1970, 1, 1, 0, 0);

    public PolicyIndexSyncService(ElasticsearchClient client,
                                  EmploymentPolicyMapper policyMapper,
                                  PolicySearchMapper policySearchMapper,
                                  SearchIndexManager indexManager) {
        this.client = client;
        this.policyMapper = policyMapper;
        this.policySearchMapper = policySearchMapper;
        this.indexManager = indexManager;
    }

    public void upsert(EmploymentPolicy policy) {
        if (policy == null || policy.getId() == null) {
            return;
        }
        try {
            indexManager.ensureIndex(SearchIndexManager.INDEX_POLICY);
            client.index(i -> i.index(SearchIndexManager.INDEX_POLICY)
                    .id(String.valueOf(policy.getId()))
                    .document(toDocument(policy)));
        } catch (Exception ex) {
            log.warn("政策索引写入失败 policyId={}：{}", policy.getId(), ex.getMessage());
        }
    }

    public void delete(Long policyId) {
        if (policyId == null) {
            return;
        }
        try {
            client.delete(d -> d.index(SearchIndexManager.INDEX_POLICY).id(String.valueOf(policyId)));
        } catch (Exception ex) {
            log.warn("政策索引删除失败 policyId={}：{}", policyId, ex.getMessage());
        }
    }

    public long rebuildAll() {
        try {
            indexManager.recreate(SearchIndexManager.INDEX_POLICY);
            List<EmploymentPolicy> policies = policyMapper.selectList(Wrappers.emptyWrapper());
            List<BulkOperation> ops = new ArrayList<>(BULK_SIZE);
            long total = 0;
            for (EmploymentPolicy policy : policies) {
                ops.add(BulkOperation.of(b -> b.index(ix -> ix
                        .index(SearchIndexManager.INDEX_POLICY)
                        .id(String.valueOf(policy.getId()))
                        .document(toDocument(policy)))));
                if (ops.size() >= BULK_SIZE) {
                    total += flush(ops);
                    ops.clear();
                }
            }
            total += flush(ops);
            log.info("政策索引重建完成，共 {} 条", total);
            return total;
        } catch (Exception ex) {
            log.error("政策索引重建失败：{}", ex.getMessage(), ex);
            throw new IllegalStateException("政策索引重建失败: " + ex.getMessage(), ex);
        }
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void syncIncremental() {
        try {
            indexManager.ensureIndex(SearchIndexManager.INDEX_POLICY);
            while (true) {
                List<EmploymentPolicy> batch = policySearchMapper.selectChangedSince(watermark, FETCH_LIMIT);
                if (batch.isEmpty()) {
                    break;
                }
                LocalDateTime maxUpdated = watermark;
                for (EmploymentPolicy policy : batch) {
                    if (isDeleted(policy)) {
                        delete(policy.getId());
                    } else {
                        indexDoc(policy);
                    }
                    if (policy.getUpdatedAt() != null && policy.getUpdatedAt().isAfter(maxUpdated)) {
                        maxUpdated = policy.getUpdatedAt();
                    }
                }
                watermark = maxUpdated;
                if (batch.size() < FETCH_LIMIT) {
                    break;
                }
            }
        } catch (Exception ex) {
            log.warn("政策增量同步失败（将在下次重试）：{}", ex.getMessage());
        }
    }

    private void indexDoc(EmploymentPolicy policy) {
        try {
            client.index(i -> i.index(SearchIndexManager.INDEX_POLICY)
                    .id(String.valueOf(policy.getId()))
                    .document(toDocument(policy)));
        } catch (Exception ex) {
            log.warn("政策索引写入失败 policyId={}：{}", policy.getId(), ex.getMessage());
        }
    }

    private long flush(List<BulkOperation> ops) throws Exception {
        if (ops.isEmpty()) {
            return 0;
        }
        var resp = client.bulk(b -> b.index(SearchIndexManager.INDEX_POLICY).operations(ops));
        if (resp.errors()) {
            resp.items().stream()
                    .filter(it -> it.error() != null)
                    .limit(3)
                    .forEach(it -> log.warn("Bulk 写入错误 {}: {}", it.id(), it.error().reason()));
        }
        return ops.size();
    }

    private boolean isDeleted(EmploymentPolicy policy) {
        return policy.getDeleted() != null && policy.getDeleted() == 1;
    }

    private PolicyDocument toDocument(EmploymentPolicy policy) {
        return new PolicyDocument(
                policy.getId(),
                policy.getTitle(),
                policy.getIssuingDepartment(),
                toEpochMillis(policy.getPublishDate()),
                policy.getContent(),
                policy.getSourceUrl(),
                policy.getStatus(),
                policy.getDataSource(),
                policy.getCategoryId(),
                toEpochMillis(policy.getCreatedAt()),
                toEpochMillis(policy.getUpdatedAt()));
    }

    private static Long toEpochMillis(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static Long toEpochMillis(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
