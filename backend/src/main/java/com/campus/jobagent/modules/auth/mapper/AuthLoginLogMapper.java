package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.auth.entity.AuthLoginLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AuthLoginLogMapper extends BaseMapper<AuthLoginLog> {

    @Select("""
            SELECT *
            FROM auth_login_log
            WHERE user_id = #{userId}
            ORDER BY created_at DESC, id DESC
            """)
    IPage<AuthLoginLog> selectPageByUserId(
            Page<AuthLoginLog> page,
            @Param("userId") Long userId);
}
