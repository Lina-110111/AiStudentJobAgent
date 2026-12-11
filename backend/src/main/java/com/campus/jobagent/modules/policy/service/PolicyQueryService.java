package com.campus.jobagent.modules.policy.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.policy.dto.PolicyPageQuery;
import com.campus.jobagent.modules.policy.vo.PolicyCategoryView;
import com.campus.jobagent.modules.policy.vo.PolicyDetailView;
import com.campus.jobagent.modules.policy.vo.PolicyListItemView;

import java.util.List;

public interface PolicyQueryService {

    List<PolicyCategoryView> listCategories();

    PageResult<PolicyListItemView> page(PolicyPageQuery query, boolean includeAllStatus);

    List<PolicyListItemView> search(String keyword, Integer limit);

    PolicyDetailView detail(Long policyId);
}
