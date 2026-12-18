package com.campus.jobagent.modules.search.service;

import com.campus.jobagent.modules.search.vo.IndexStatusView;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 索引管理：查询状态与全量重建（对应"索引管理机制"交付项）。
 */
@Service
public class IndexAdminService {

    private final SearchIndexManager indexManager;
    private final JobIndexSyncService jobIndexSyncService;
    private final PolicyIndexSyncService policyIndexSyncService;

    public IndexAdminService(SearchIndexManager indexManager,
                             JobIndexSyncService jobIndexSyncService,
                             PolicyIndexSyncService policyIndexSyncService) {
        this.indexManager = indexManager;
        this.jobIndexSyncService = jobIndexSyncService;
        this.policyIndexSyncService = policyIndexSyncService;
    }

    public List<IndexStatusView> status() {
        return List.of(
                statusOf(SearchIndexManager.INDEX_JOB),
                statusOf(SearchIndexManager.INDEX_POLICY));
    }

    public IndexStatusView rebuildJobs() {
        jobIndexSyncService.rebuildAll();
        return statusOf(SearchIndexManager.INDEX_JOB);
    }

    public IndexStatusView rebuildPolicies() {
        policyIndexSyncService.rebuildAll();
        return statusOf(SearchIndexManager.INDEX_POLICY);
    }

    private IndexStatusView statusOf(String index) {
        return new IndexStatusView(index, indexManager.exists(index), indexManager.docCount(index));
    }
}
