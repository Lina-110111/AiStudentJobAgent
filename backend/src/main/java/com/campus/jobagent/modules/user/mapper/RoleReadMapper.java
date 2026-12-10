package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.user.mapper.projection.RoleAggregateRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RoleReadMapper {

    @Select("""
            <script>
            SELECT role_row.id,
                   role_row.role_code,
                   role_row.role_name,
                   role_row.description,
                   role_row.status,
                   COUNT(DISTINCT permission_row.id) AS permission_count,
                   COUNT(DISTINCT user_row.id) AS user_count
            FROM sys_role role_row
            LEFT JOIN sys_role_permission role_permission
                ON role_permission.role_id = role_row.id
            LEFT JOIN sys_permission permission_row
                ON permission_row.id = role_permission.permission_id
               AND permission_row.deleted = 0
            LEFT JOIN sys_user_role user_role
                ON user_role.role_id = role_row.id
            LEFT JOIN sys_user user_row
                ON user_row.id = user_role.user_id
               AND user_row.deleted = 0
            WHERE role_row.deleted = 0
              <if test="keyword != null and keyword != ''">
                AND (
                    role_row.role_code LIKE CONCAT('%', #{keyword}, '%')
                    OR role_row.role_name LIKE CONCAT('%', #{keyword}, '%')
                )
              </if>
              <if test="status != null">
                AND role_row.status = #{status}
              </if>
            GROUP BY role_row.id,
                     role_row.role_code,
                     role_row.role_name,
                     role_row.description,
                     role_row.status
            ORDER BY role_row.id
            </script>
            """)
    IPage<RoleAggregateRow> selectRolePage(
            Page<RoleAggregateRow> page,
            @Param("keyword") String keyword,
            @Param("status") Integer status);

    @Select("""
            SELECT role_row.id,
                   role_row.role_code,
                   role_row.role_name,
                   role_row.description,
                   role_row.status,
                   COUNT(DISTINCT permission_row.id) AS permission_count,
                   COUNT(DISTINCT user_row.id) AS user_count
            FROM sys_role role_row
            LEFT JOIN sys_role_permission role_permission
                ON role_permission.role_id = role_row.id
            LEFT JOIN sys_permission permission_row
                ON permission_row.id = role_permission.permission_id
               AND permission_row.deleted = 0
            LEFT JOIN sys_user_role user_role
                ON user_role.role_id = role_row.id
            LEFT JOIN sys_user user_row
                ON user_row.id = user_role.user_id
               AND user_row.deleted = 0
            WHERE role_row.id = #{roleId}
              AND role_row.deleted = 0
            GROUP BY role_row.id,
                     role_row.role_code,
                     role_row.role_name,
                     role_row.description,
                     role_row.status
            """)
    RoleAggregateRow selectRoleById(@Param("roleId") Long roleId);

    @Select("""
            SELECT role_row.id,
                   role_row.role_code,
                   role_row.role_name,
                   role_row.description,
                   role_row.status,
                   COUNT(DISTINCT permission_row.id) AS permission_count,
                   COUNT(DISTINCT user_row.id) AS user_count
            FROM sys_role role_row
            LEFT JOIN sys_role_permission role_permission
                ON role_permission.role_id = role_row.id
            LEFT JOIN sys_permission permission_row
                ON permission_row.id = role_permission.permission_id
               AND permission_row.deleted = 0
            LEFT JOIN sys_user_role user_role
                ON user_role.role_id = role_row.id
            LEFT JOIN sys_user user_row
                ON user_row.id = user_role.user_id
               AND user_row.deleted = 0
            WHERE role_row.role_code = #{roleCode}
              AND role_row.deleted = 0
            GROUP BY role_row.id,
                     role_row.role_code,
                     role_row.role_name,
                     role_row.description,
                     role_row.status
            """)
    RoleAggregateRow selectRoleByCode(@Param("roleCode") String roleCode);
}
