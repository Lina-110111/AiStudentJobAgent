package com.campus.jobagent.modules.policy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.policy.dto.PolicySaveRequest;
import com.campus.jobagent.modules.policy.entity.EmploymentPolicy;
import com.campus.jobagent.modules.policy.entity.PolicyCategory;
import com.campus.jobagent.modules.policy.entity.PolicyKnowledgeChunk;
import com.campus.jobagent.modules.policy.enums.PolicyDataSource;
import com.campus.jobagent.modules.policy.enums.PolicyStatus;
import com.campus.jobagent.modules.policy.mapper.EmploymentPolicyMapper;
import com.campus.jobagent.modules.policy.mapper.PolicyCategoryMapper;
import com.campus.jobagent.modules.policy.mapper.PolicyKnowledgeChunkMapper;
import com.campus.jobagent.modules.policy.vo.PolicyChunkRebuildView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
public class PolicyAdminServiceImpl implements PolicyAdminService {

    private static final String INDEX_STATUS_INDEXED = "INDEXED";

    private static final int MAX_CHUNK_COUNT = 100;

    private final EmploymentPolicyMapper policyMapper;

    private final PolicyCategoryMapper categoryMapper;

    private final PolicyKnowledgeChunkMapper chunkMapper;

    private final PolicyTextAnalyzer policyTextAnalyzer;

    private final PolicyQueryService policyQueryService;

    public PolicyAdminServiceImpl(
            EmploymentPolicyMapper policyMapper,
            PolicyCategoryMapper categoryMapper,
            PolicyKnowledgeChunkMapper chunkMapper,
            PolicyTextAnalyzer policyTextAnalyzer,
            PolicyQueryService policyQueryService) {
        this.policyMapper = policyMapper;
        this.categoryMapper = categoryMapper;
        this.chunkMapper = chunkMapper;
        this.policyTextAnalyzer = policyTextAnalyzer;
        this.policyQueryService = policyQueryService;
    }

    @Override
    @Transactional
    public PolicyDetailView create(PolicySaveRequest request) {
        PolicyCategory category = requireCategory(request.categoryId());
        EmploymentPolicy policy = new EmploymentPolicy();
        applyRequest(policy, request, category, PolicyStatus.PUBLISHED);
        policy.setDataSource(PolicyDataSource.OFFICIAL.name());
        try {
            policyMapper.insert(policy);
        } catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.CONFLICT, "政策标题已存在，请修改标题后重试");
        }
        buildChunks(policy, category);
        return policyQueryService.detail(policy.getId());
    }

    @Override
    @Transactional
    public PolicyDetailView update(Long policyId, PolicySaveRequest request) {
        EmploymentPolicy policy = requirePolicy(policyId);
        PolicyCategory category = requireCategory(request.categoryId());
        applyRequest(policy, request, category, parseStatus(policy.getStatus()));
        if (!StringUtils.hasText(policy.getDataSource())) {
            policy.setDataSource(PolicyDataSource.OFFICIAL.name());
        }
        try {
            policyMapper.updateById(policy);
        } catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.CONFLICT, "政策标题已存在，请修改标题后重试");
        }
        buildChunks(policy, category);
        return policyQueryService.detail(policyId);
    }

    @Override
    @Transactional
    public PolicyChunkRebuildView updateStatus(Long policyId, String status) {
        EmploymentPolicy policy = requirePolicy(policyId);
        PolicyStatus target = requireStatus(status);
        policy.setStatus(target.name());
        policyMapper.updateById(policy);
        if (target == PolicyStatus.PUBLISHED) {
            buildChunks(policy, categoryMapper.selectById(policy.getCategoryId()));
        }
        return new PolicyChunkRebuildView(
                policyId, countChunks(policyId), INDEX_STATUS_INDEXED);
    }

    @Override
    @Transactional
    public PolicyChunkRebuildView rebuildChunks(Long policyId) {
        EmploymentPolicy policy = requirePolicy(policyId);
        PolicyCategory category = categoryMapper.selectById(policy.getCategoryId());
        buildChunks(policy, category);
        return new PolicyChunkRebuildView(
                policyId, countChunks(policyId), INDEX_STATUS_INDEXED);
    }

    private void buildChunks(EmploymentPolicy policy, PolicyCategory category) {
        chunkMapper.purgeByPolicyId(policy.getId());
        List<String> pieces = policyTextAnalyzer.splitIntoChunks(policy.getContent());
        if (pieces.isEmpty()) {
            return;
        }
        String keywords = (category == null ? "" : category.getCategoryName())
                + "," + policy.getTitle();
        int chunkNo = 1;
        for (String piece : pieces) {
            if (chunkNo > MAX_CHUNK_COUNT) {
                break;
            }
            PolicyKnowledgeChunk chunk = new PolicyKnowledgeChunk();
            chunk.setPolicyId(policy.getId());
            chunk.setChunkNo(chunkNo);
            chunk.setContent(piece);
            chunk.setKeywords(keywords);
            chunk.setIndexStatus(INDEX_STATUS_INDEXED);
            chunkMapper.insert(chunk);
            chunkNo++;
        }
    }

    private int countChunks(Long policyId) {
        Long count = chunkMapper.selectCount(
                new LambdaQueryWrapper<PolicyKnowledgeChunk>()
                        .eq(PolicyKnowledgeChunk::getPolicyId, policyId));
        return count == null ? 0 : count.intValue();
    }

    private void applyRequest(
            EmploymentPolicy policy,
            PolicySaveRequest request,
            PolicyCategory category,
            PolicyStatus fallbackStatus) {
        policy.setCategoryId(category.getId());
        policy.setTitle(request.title().trim());
        policy.setIssuingDepartment(trimToNull(request.issuingDepartment()));
        policy.setPublishDate(request.publishDate());
        policy.setContent(request.content().trim());
        policy.setSourceUrl(trimToNull(request.sourceUrl()));
        policy.setStatus(resolveStatus(request.status(), fallbackStatus).name());
    }

    private EmploymentPolicy requirePolicy(Long policyId) {
        EmploymentPolicy policy = policyId == null ? null : policyMapper.selectById(policyId);
        if (policy == null) {
            throw new BizException(ResultCode.NOT_FOUND, "政策不存在或已删除");
        }
        return policy;
    }

    private PolicyCategory requireCategory(Long categoryId) {
        PolicyCategory category = categoryId == null ? null : categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "政策分类不存在");
        }
        return category;
    }

    private PolicyStatus resolveStatus(String status, PolicyStatus fallbackStatus) {
        if (!StringUtils.hasText(status)) {
            return fallbackStatus == null ? PolicyStatus.PUBLISHED : fallbackStatus;
        }
        return requireStatus(status);
    }

    private PolicyStatus requireStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new BizException(ResultCode.PARAM_INVALID, "政策状态不能为空");
        }
        try {
            return PolicyStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, "政策状态不正确");
        }
    }

    private PolicyStatus parseStatus(String status) {
        return StringUtils.hasText(status) ? requireStatus(status) : PolicyStatus.PUBLISHED;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
