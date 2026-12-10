package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {

    @Select("""
            SELECT role_id
            FROM sys_user_role
            WHERE user_id = #{userId}
            ORDER BY role_id
            """)
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT *
            FROM sys_user_role
            WHERE user_id IN
            <foreach collection="userIds" item="userId"
                     open="(" separator="," close=")">
              #{userId}
            </foreach>
            ORDER BY user_id, role_id
            </script>
            """)
    List<SysUserRole> selectByUserIds(@Param("userIds") List<Long> userIds);
}
