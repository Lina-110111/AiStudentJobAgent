package com.campus.jobagent.modules.user.mapper;

import com.campus.jobagent.modules.user.mapper.projection.PermissionReadRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermissionReadMapper {

    @Select("""
            SELECT permission_row.id,
                   permission_row.permission_code,
                   permission_row.permission_name,
                   permission_row.permission_type,
                   permission_row.resource_path,
                   permission_row.http_method,
                   permission_row.parent_id,
                   permission_row.sort_no,
                   permission_row.status
            FROM sys_permission permission_row
            JOIN sys_role_permission role_permission
                ON role_permission.permission_id = permission_row.id
            JOIN sys_role role_row
                ON role_row.id = role_permission.role_id
            WHERE role_row.role_code = #{roleCode}
              AND role_row.deleted = 0
              AND permission_row.deleted = 0
            ORDER BY CASE permission_row.permission_type
                         WHEN 'MENU' THEN 1
                         WHEN 'PAGE' THEN 2
                         WHEN 'BUTTON' THEN 3
                         WHEN 'API' THEN 4
                         WHEN 'DATA' THEN 5
                         ELSE 99
                     END,
                     permission_row.sort_no,
                     permission_row.id
            """)
    List<PermissionReadRow> selectByRoleCode(
            @Param("roleCode") String roleCode);

    @Select("""
            <script>
            SELECT permission_row.id,
                   permission_row.permission_code,
                   permission_row.permission_name,
                   permission_row.permission_type,
                   permission_row.resource_path,
                   permission_row.http_method,
                   permission_row.parent_id,
                   permission_row.sort_no,
                   permission_row.status
            FROM sys_permission permission_row
            WHERE permission_row.deleted = 0
              <if test="permissionType != null and permissionType != ''">
                AND permission_row.permission_type = #{permissionType}
              </if>
            ORDER BY CASE permission_row.permission_type
                         WHEN 'MENU' THEN 1
                         WHEN 'PAGE' THEN 2
                         WHEN 'BUTTON' THEN 3
                         WHEN 'API' THEN 4
                         WHEN 'DATA' THEN 5
                         ELSE 99
                     END,
                     permission_row.sort_no,
                     permission_row.id
            </script>
            """)
    List<PermissionReadRow> selectForTree(
            @Param("permissionType") String permissionType);
}
