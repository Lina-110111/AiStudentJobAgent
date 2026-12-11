package com.campus.jobagent.modules.policy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.policy.dto.PolicyPageQuery;
import com.campus.jobagent.modules.policy.entity.EmploymentPolicy;
import com.campus.jobagent.modules.policy.entity.PolicyCategory;
import com.campus.jobagent.modules.policy.entity.PolicyKnowledgeChunk;
import com.campus.jobagent.modules.policy.enums.PolicyStatus;
import com.campus.jobagent.modules.policy.mapper.EmploymentPolicyMapper;
import com.campus.jobagent.modules.policy.mapper.PolicyCategoryMapper;
import com.campus.jobagent.modules.policy.mapper.PolicyKnowledgeChunkMapper;
import com.campus.jobagent.modules.policy.mapper.projection.CategoryCountRow;
import com.campus.jobagent.modules.policy.vo.PolicyCategoryView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;
import com.campus.jobagent.modules.policy.vo.PolicyListItemView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PolicyQueryServiceImpl implements PolicyQueryService {

    private static final int MAX_SEARCH_LIMIT = 20;

    private static final int SUMMARY_LENGTH = 120;

    private final EmploymentPolicyMapper policyMapper;

    private final PolicyCategoryMapper categoryMapper;

    private final PolicyKnowledgeChunkMapper chunkMapper;

    public PolicyQueryServiceImpl(
            EmploymentPolicyMapper policyMapper,
            PolicyCategoryMapper categoryMapper,
            PolicyKnowledgeChunkMapper chunkMapper) {
        this.policyMapper = policyMapper;
        this.categoryMapper = categoryMapper;
        this.chunkMapper = chunkMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PolicyCategoryView> listCategories() {
        List<PolicyCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<PolicyCategory>()
                        .orderByAsc(PolicyCategory::getId));
        Map<Long, Long> counts = new HashMap<>();
        for (CategoryCountRow row : policyMapper.selectPublishedCountByCategory()) {
            counts.put(row.getCategoryId(), row.getTotal());
        }
        return categories.stream()
                .map(category -> new PolicyCategoryView(
                        category.getId(),
                        category.getCategoryName(),
                        category.getDescription(),
                        counts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<PolicyListItemView> page(PolicyPageQuery query, boolean includeAllStatus) {
        long page = query.page() == null ? 1 : query.page();
        long size = query.size() == null ? 10 : query.size();
        LambdaQueryWrapper<EmploymentPolicy> wrapper = new LambdaQueryWrapper<>();
        if (!includeAllStatus) {
            wrapper.eq(EmploymentPolicy::getStatus, PolicyStatus.PUBLISHED.name());
        } else if (StringUtils.hasText(query.status())) {
            wrapper.eq(EmploymentPolicy::getStatus, query.status().trim());
        }
        if (query.categoryId() != null) {
            wrapper.eq(EmploymentPolicy::getCategoryId, query.categoryId());
        }
        if (StringUtils.hasText(query.keyword())) {
            String keyword = query.keyword().trim();
            wrapper.and(condition -> condition
                    .like(EmploymentPolicy::getTitle, keyword)
                    .or()
                    .like(EmploymentPolicy::getIssuingDepartment, keyword)
                    .or()
                    .like(EmploymentPolicy::getContent, keyword));
        }
        wrapper.orderByDesc(EmploymentPolicy::getPublishDate)
                .orderByDesc(EmploymentPolicy::getId);

        Page<EmploymentPolicy> result = policyMapper.selectPage(new Page<>(page, size), wrapper);
        Map<Long, String> categoryNames = loadCategoryNames();
        List<PolicyListItemView> records = result.getRecords().stream()
                .map(policy -> toListItem(policy, categoryNames.get(policy.getCategoryId())))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PolicyListItemView> search(String keyword, Integer limit) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        int size = limit == null || limit <= 0 ? 10 : Math.min(limit, MAX_SEARCH_LIMIT);
        String trimmed = keyword.trim();
        LambdaQueryWrapper<EmploymentPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmploymentPolicy::getStatus, PolicyStatus.PUBLISHED.name())
                .and(condition -> condition
                        .like(EmploymentPolicy::getTitle, trimmed)
                        .or()
                        .like(EmploymentPolicy::getIssuingDepartment, trimmed)
                        .or()
                        .like(EmploymentPolicy::getContent, trimmed))
                .orderByDesc(EmploymentPolicy::getPublishDate)
                .orderByDesc(EmploymentPolicy::getId)
                .last("LIMIT " + size);

        Map<Long, String> categoryNames = loadCategoryNames();
        return policyMapper.selectList(wrapper).stream()
                .map(policy -> toListItem(policy, categoryNames.get(policy.getCategoryId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyDetailView detail(Long policyId) {
        EmploymentPolicy policy = policyId == null ? null : policyMapper.selectById(policyId);
        if (policy == null) {
            throw new BizException(ResultCode.NOT_FOUND, "政策不存在或已删除");
        }
        PolicyCategory category = categoryMapper.selectById(policy.getCategoryId());
        Long chunkCount = chunkMapper.selectCount(
                new LambdaQueryWrapper<PolicyKnowledgeChunk>()
                        .eq(PolicyKnowledgeChunk::getPolicyId, policyId));
        return new PolicyDetailView(
                policy.getId(),
                policy.getCategoryId(),
                category == null ? null : category.getCategoryName(),
                policy.getTitle(),
                policy.getIssuingDepartment(),
                policy.getPublishDate(),
                policy.getContent(),
                policy.getSourceUrl(),
                policy.getStatus(),
                policy.getDataSource(),
                chunkCount == null ? 0 : chunkCount,
                policy.getUpdatedAt());
    }

    private Map<Long, String> loadCategoryNames() {
        Map<Long, String> names = new HashMap<>();
        for (PolicyCategory category : categoryMapper.selectList(null)) {
            names.put(category.getId(), category.getCategoryName());
        }
        return names;
    }

    private PolicyListItemView toListItem(EmploymentPolicy policy, String categoryName) {
        return new PolicyListItemView(
                policy.getId(),
                policy.getTitle(),
                policy.getCategoryId(),
                categoryName,
                policy.getIssuingDepartment(),
                policy.getPublishDate(),
                policy.getStatus(),
                policy.getDataSource(),
                summary(policy.getContent()),
                policy.getUpdatedAt());
    }

    private String summary(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String text = content.replace('\r', ' ').replace('\n', ' ').trim();
        return text.length() <= SUMMARY_LENGTH
                ? text
                : text.substring(0, SUMMARY_LENGTH) + "...";
    }
}
