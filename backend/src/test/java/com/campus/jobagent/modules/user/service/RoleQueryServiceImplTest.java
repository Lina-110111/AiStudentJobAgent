package com.campus.jobagent.modules.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.user.dto.RolePageQuery;
import com.campus.jobagent.modules.user.mapper.RoleReadMapper;
import com.campus.jobagent.modules.user.mapper.projection.RoleAggregateRow;
import com.campus.jobagent.modules.user.vo.RoleDetailView;
import com.campus.jobagent.modules.user.vo.RoleListItemView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleQueryServiceImplTest {

    @Mock
    private RoleReadMapper roleReadMapper;

    private RoleQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RoleQueryServiceImpl(roleReadMapper);
    }

    @Test
    void rolePageReturnsCountsAndPagination() {
        Page<RoleAggregateRow> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(java.util.List.of(row()));
        when(roleReadMapper.selectRolePage(any(), eq("STUDENT"), eq(1)))
                .thenReturn(page);

        PageResult<RoleListItemView> result = service.page(
                new RolePageQuery(1, 10, " STUDENT ", 1));

        assertEquals(1, result.total());
        assertEquals("STUDENT", result.records().get(0).roleCode());
        assertEquals(6, result.records().get(0).permissionCount());
        assertEquals(3, result.records().get(0).userCount());
    }

    @Test
    void roleDetailReturnsRole() {
        when(roleReadMapper.selectRoleById(1L)).thenReturn(row());

        RoleDetailView result = service.detail(1L);

        assertEquals("学生", result.roleName());
        assertEquals(1, result.status());
    }

    @Test
    void missingRoleReturnsNotFound() {
        when(roleReadMapper.selectRoleById(99L)).thenReturn(null);
        assertThrows(BizException.class, () -> service.detail(99L));
    }

    private RoleAggregateRow row() {
        RoleAggregateRow row = new RoleAggregateRow();
        row.setId(1L);
        row.setRoleCode("STUDENT");
        row.setRoleName("学生");
        row.setDescription("学生用户");
        row.setStatus(1);
        row.setPermissionCount(6L);
        row.setUserCount(3L);
        return row;
    }
}
