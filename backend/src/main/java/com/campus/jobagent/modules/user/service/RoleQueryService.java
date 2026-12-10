package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.RolePageQuery;
import com.campus.jobagent.modules.user.vo.RoleDetailView;
import com.campus.jobagent.modules.user.vo.RoleListItemView;

public interface RoleQueryService {

    PageResult<RoleListItemView> page(RolePageQuery query);

    RoleDetailView detail(Long roleId);
}
