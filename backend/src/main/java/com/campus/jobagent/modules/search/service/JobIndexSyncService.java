package com.campus.jobagent.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.jobagent.modules.job.entity.CompanyRef;
import com.campus.jobagent.modules.job.entity.JobPost;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.search.document.JobPostDocument;
import com.campus.jobagent.modules.search.mapper.JobSearchMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 岗位索引与 DB 一致性：岗位增/改/删后由 JobServiceImpl 调用本类双写 ES（低延迟），
 * 另每 60s 按 updated_at 水位增量拉取变更（含已逻辑删除记录，用于从 ES 移除），
 * 兜底修复 SQL 直插/直改绕过应用层双写导致的不一致；首次启动 30s 后会从 1970 水位
 * 全量回填，保证干净环境开箱即有数据。写入失败只记日志，不抛出，避免影响主流程。
 */
@Service
public class JobIndexSyncService {

    private static final Logger log = LoggerFactory.getLogger(JobIndexSyncService.class);
    private static final int BULK_SIZE = 200;
    private static final int FETCH_LIMIT = 500;

    private final ElasticsearchClient client;
    private final JobPostMapper jobPostMapper;
    private final CompanyRefMapper companyRefMapper;
    private final JobSearchMapper jobSearchMapper;
    private final SearchIndexManager indexManager;

    private volatile LocalDateTime watermark = LocalDateTime.of(1970, 1, 1, 0, 0);

    public JobIndexSyncService(ElasticsearchClient client,
                               JobPostMapper jobPostMapper,
                               CompanyRefMapper companyRefMapper,
                               JobSearchMapper jobSearchMapper,
                               SearchIndexManager indexManager) {
        this.client = client;
        this.jobPostMapper = jobPostMapper;
        this.companyRefMapper = companyRefMapper;
        this.jobSearchMapper = jobSearchMapper;
        this.indexManager = indexManager;
    }

    public void upsert(JobPost job) {
        if (job == null || job.getId() == null) {
            return;
        }
        try {
            indexManager.ensureIndex(SearchIndexManager.INDEX_JOB);
            JobPostDocument doc = toDocument(job, resolveCompanyName(job.getCompanyId()));
            client.index(i -> i.index(SearchIndexManager.INDEX_JOB)
                    .id(String.valueOf(doc.id()))
                    .document(doc));
        } catch (Exception ex) {
            log.warn("岗位索引写入失败 jobId={}：{}", job.getId(), ex.getMessage());
        }
    }

    public void delete(Long jobId) {
        if (jobId == null) {
            return;
        }
        try {
            client.delete(d -> d.index(SearchIndexManager.INDEX_JOB).id(String.valueOf(jobId)));
        } catch (Exception ex) {
            log.warn("岗位索引删除失败 jobId={}：{}", jobId, ex.getMessage());
        }
    }

    public long rebuildAll() {
        try {
            indexManager.recreate(SearchIndexManager.INDEX_JOB);
            List<JobPost> jobs = jobPostMapper.selectList(Wrappers.emptyWrapper());
            Map<Long, String> companyNames = resolveCompanyNames(jobs);
            List<BulkOperation> ops = new ArrayList<>(BULK_SIZE);
            long total = 0;
            for (JobPost job : jobs) {
                ops.add(BulkOperation.of(b -> b.index(ix -> ix
                        .index(SearchIndexManager.INDEX_JOB)
                        .id(String.valueOf(job.getId()))
                        .document(toDocument(job, companyNames.get(job.getCompanyId()))))));
                if (ops.size() >= BULK_SIZE) {
                    total += flush(ops);
                    ops.clear();
                }
            }
            total += flush(ops);
            log.info("岗位索引重建完成，共 {} 条", total);
            return total;
        } catch (Exception ex) {
            log.error("岗位索引重建失败：{}", ex.getMessage(), ex);
            throw new IllegalStateException("岗位索引重建失败: " + ex.getMessage(), ex);
        }
    }

    /**
     * 定时增量同步：按 updated_at 水位拉取变更，含已逻辑删除记录（用于从 ES 移除）。
     * 水位从 1970 起，首次执行即全量回填，解决 SQL 直插种子数据绕过应用层双写导致的空索引。
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void syncIncremental() {
        try {
            indexManager.ensureIndex(SearchIndexManager.INDEX_JOB);
            while (true) {
                List<JobPost> batch = jobSearchMapper.selectChangedSince(watermark, FETCH_LIMIT);
                if (batch.isEmpty()) {
                    break;
                }
                Map<Long, String> companyNames = resolveCompanyNames(batch);
                LocalDateTime maxUpdated = watermark;
                for (JobPost job : batch) {
                    if (isDeleted(job)) {
                        delete(job.getId());
                    } else {
                        indexDoc(job, companyNames.get(job.getCompanyId()));
                    }
                    if (job.getUpdatedAt() != null && job.getUpdatedAt().isAfter(maxUpdated)) {
                        maxUpdated = job.getUpdatedAt();
                    }
                }
                watermark = maxUpdated;
                if (batch.size() < FETCH_LIMIT) {
                    break;
                }
            }
        } catch (Exception ex) {
            log.warn("岗位增量同步失败（将在下次重试）：{}", ex.getMessage());
        }
    }

    private void indexDoc(JobPost job, String companyName) {
        try {
            client.index(i -> i.index(SearchIndexManager.INDEX_JOB)
                    .id(String.valueOf(job.getId()))
                    .document(toDocument(job, companyName)));
        } catch (Exception ex) {
            log.warn("岗位索引写入失败 jobId={}：{}", job.getId(), ex.getMessage());
        }
    }

    private boolean isDeleted(JobPost job) {
        return job.getDeleted() != null && job.getDeleted() == 1;
    }

    private long flush(List<BulkOperation> ops) throws Exception {
        if (ops.isEmpty()) {
            return 0;
        }
        var resp = client.bulk(b -> b.index(SearchIndexManager.INDEX_JOB).operations(ops));
        if (resp.errors()) {
            resp.items().stream()
                    .filter(it -> it.error() != null)
                    .limit(3)
                    .forEach(it -> log.warn("Bulk 写入错误 {}: {}", it.id(), it.error().reason()));
        }
        return ops.size();
    }

    private String resolveCompanyName(Long companyId) {
        if (companyId == null) {
            return null;
        }
        CompanyRef ref = companyRefMapper.selectById(companyId);
        return ref == null ? null : ref.getCompanyName();
    }

    private Map<Long, String> resolveCompanyNames(List<JobPost> jobs) {
        Set<Long> ids = jobs.stream()
                .map(JobPost::getCompanyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return companyRefMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(CompanyRef::getId, CompanyRef::getCompanyName, (a, b) -> a));
    }

    private JobPostDocument toDocument(JobPost job, String companyName) {
        return new JobPostDocument(
                job.getId(),
                job.getJobName(),
                job.getJobType(),
                job.getCity(),
                job.getEducationRequirement(),
                job.getSalaryMin() == null ? null : job.getSalaryMin().doubleValue(),
                job.getSalaryMax() == null ? null : job.getSalaryMax().doubleValue(),
                job.getJobDescription(),
                job.getRequirements(),
                job.getStatus() == null ? null : job.getStatus().name(),
                job.getCompanyId(),
                companyName,
                toEpochMillis(job.getDeadline()),
                toEpochMillis(job.getCreatedAt()),
                toEpochMillis(job.getUpdatedAt()));
    }

    private static Long toEpochMillis(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
