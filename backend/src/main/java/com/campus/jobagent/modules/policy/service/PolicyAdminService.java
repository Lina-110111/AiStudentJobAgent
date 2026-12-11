package com.campus.jobagent.modules.policy.service;

import com.campus.jobagent.modules.policy.dto.PolicySaveRequest;
import com.campus.jobagent.modules.policy.vo.PolicyChunkRebuildView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;

public interface PolicyAdminService {

    PolicyDetailView create(PolicySaveRequest request);

    PolicyDetailView update(Long policyId, PolicySaveRequest request);

    PolicyChunkRebuildView updateStatus(Long policyId, String status);

    PolicyChunkRebuildView rebuildChunks(Long policyId);
}
