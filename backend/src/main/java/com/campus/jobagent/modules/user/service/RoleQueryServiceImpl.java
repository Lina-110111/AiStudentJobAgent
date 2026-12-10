package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.RolePageQuery;
import com.campus.jobagent.modules.user.mapper.RoleReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.RoleAggregateRow;
import com.campus.jobagent.modules.user.vo.RoleDetailView;
import com.campus.jobagent.modules.user.vo.RoleListItemView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class RoleQueryServiceImpl implements RoleQueryService {

    private final RoleReadMapper roleReadMapper;

    public RoleQueryServiceImpl(RoleReadMapper roleReadMapper) {
        this.roleReadMapper = roleReadMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<RoleListItemView> page(RolePageQuery query) {
        long pageNumber = query.page() == null ? 1 : query.page();
        long pageSize = query.size() == null ? 10 : query.size();
        IPage<RoleAggregateRow> result = roleReadMapper.selectRolePage(
                new Page<>(pageNumber, pageSize),
                StringUtils.hasText(query.keyword()) ? query.keyword().trim() : null,
                query.status());
        return new PageResult<>(
                result.getRecords().stream()
                        .map(row -> new RoleListItemView(
                                row.getId(),
                                row.getRoleCode(),
                                row.getRoleName(),
                                row.getDescription(),
                                row.getStatus(),
                                nullSafe(row.getPermissionCount()),
                                nullSafe(row.getUserCount())))
                        .toList(),
                result.getTotal(),
                result.getCurrent(),
                result.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public RoleDetailView detail(Long roleId) {
        if (roleId == null || roleId <= 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "角色 ID 不正确");
        }
        RoleAggregateRow row = roleReadMapper.selectRoleById(roleId);
        if (row == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }
        return new RoleDetailView(
                row.getId(),
                row.getRoleCode(),
                row.getRoleName(),
                row.getDescription(),
                row.getStatus(),
                nullSafe(row.getPermissionCount()),
                nullSafe(row.getUserCount()));
    }

    private long nullSafe(Long value) {
        return value == null ? 0 : value;
    }
}
