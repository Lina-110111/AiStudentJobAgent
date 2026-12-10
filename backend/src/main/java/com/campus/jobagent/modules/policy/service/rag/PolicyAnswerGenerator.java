package com.campus.jobagent.modules.policy.service.rag;

import com.campus.jobagent.modules.policy.entity.PolicyQaRecord;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;
import com.campus.jobagent.modules.policy.vo.PolicyGeneratedAnswer;

import java.util.List;

public interface PolicyAnswerGenerator {

    PolicyGeneratedAnswer generate(
            String question,
            List<String> terms,
            List<PolicyChunkSearchRow> contexts,
            List<PolicyQaRecord> history);
}
