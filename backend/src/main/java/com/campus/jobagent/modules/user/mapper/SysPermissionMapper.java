package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    @Select("""
            SELECT DISTINCT permission_row.*
            FROM sys_permission permission_row
            JOIN sys_role_permission role_permission
                ON role_permission.permission_id = permission_row.id
            JOIN sys_user_role user_role
                ON user_role.role_id = role_permission.role_id
            JOIN sys_role role_row
                ON role_row.id = user_role.role_id
            WHERE user_role.user_id = #{userId}
              AND role_row.status = 1
              AND role_row.deleted = 0
              AND permission_row.status = 1
              AND permission_row.deleted = 0
            ORDER BY permission_row.sort_no, permission_row.id
            """)
    List<SysPermission> selectEnabledByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT DISTINCT permission_row.permission_code
            FROM sys_permission permission_row
            JOIN sys_role_permission role_permission
                ON role_permission.permission_id = permission_row.id
            JOIN sys_user_role user_role
                ON user_role.role_id = role_permission.role_id
            JOIN sys_role role_row
                ON role_row.id = user_role.role_id
            WHERE user_role.user_id = #{userId}
              AND role_row.status = 1
              AND role_row.deleted = 0
              AND permission_row.status = 1
              AND permission_row.deleted = 0
            ORDER BY permission_row.permission_code
            """)
    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT permission_row.*
            FROM sys_permission permission_row
            JOIN sys_role_permission role_permission
                ON role_permission.permission_id = permission_row.id
            WHERE role_permission.role_id = #{roleId}
              AND permission_row.status = 1
              AND permission_row.deleted = 0
            ORDER BY permission_row.sort_no, permission_row.id
            """)
    List<SysPermission> selectEnabledByRoleId(@Param("roleId") Long roleId);
}
