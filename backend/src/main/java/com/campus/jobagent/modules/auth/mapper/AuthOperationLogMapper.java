package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AuthOperationLogMapper extends BaseMapper<AuthOperationLog> {

    @Select("""
            SELECT *
            FROM auth_operation_log
            WHERE (target_type = 'USER' AND target_id = #{userId})
               OR operator_user_id = #{userId}
            ORDER BY created_at DESC, id DESC
            """)
    IPage<AuthOperationLog> selectPageForUser(
            Page<AuthOperationLog> page,
            @Param("userId") Long userId);
}
