package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("""
            SELECT *
            FROM sys_role
            WHERE role_code = #{roleCode}
              AND status = 1
              AND deleted = 0
            LIMIT 1
            """)
    SysRole findEnabledByRoleCode(@Param("roleCode") String roleCode);

    @Select("""
            SELECT DISTINCT role_row.*
            FROM sys_role role_row
            JOIN sys_user_role user_role ON user_role.role_id = role_row.id
            WHERE user_role.user_id = #{userId}
              AND role_row.status = 1
              AND role_row.deleted = 0
            ORDER BY role_row.id
            """)
    List<SysRole> selectEnabledByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT DISTINCT role_row.role_code
            FROM sys_role role_row
            JOIN sys_user_role user_role ON user_role.role_id = role_row.id
            WHERE user_role.user_id = #{userId}
              AND role_row.status = 1
              AND role_row.deleted = 0
            ORDER BY role_row.role_code
            """)
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);
}
