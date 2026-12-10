package com.campus.jobagent.modules.policy.service.rag;

import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;

import java.util.List;

public interface PolicyRetrievalService {

    List<PolicyChunkSearchRow> retrieve(List<String> terms);
}
