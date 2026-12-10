package com.campus.jobagent.modules.policy.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.policy.dto.PolicyQaHistoryQuery;
import com.campus.jobagent.modules.policy.dto.PolicyQaRequest;
import com.campus.jobagent.modules.policy.vo.PolicyQaAnswerView;
import com.campus.jobagent.modules.policy.vo.PolicyQaRecordView;

public interface PolicyQaService {

    PolicyQaAnswerView ask(Long userId, PolicyQaRequest request);

    PageResult<PolicyQaRecordView> history(Long userId, PolicyQaHistoryQuery query);
}
