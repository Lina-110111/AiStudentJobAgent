package com.campus.jobagent.modules.policy.vo;

public record PolicyChunkRebuildView(
        Long policyId,
        int chunkCount,
        String indexStatus
) {
}
