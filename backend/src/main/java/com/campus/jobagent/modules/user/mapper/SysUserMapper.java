package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("""
            SELECT *
            FROM sys_user
            WHERE deleted = 0
              AND (username = #{account} OR email = #{account})
            ORDER BY CASE WHEN username = #{account} THEN 0 ELSE 1 END
            LIMIT 1
            """)
    SysUser findByLoginAccount(@Param("account") String account);

    @Select("""
            SELECT *
            FROM sys_user
            WHERE deleted = 0
              AND email = #{email}
            LIMIT 1
            """)
    SysUser findByEmail(@Param("email") String email);

    @Select("""
            SELECT *
            FROM sys_user
            WHERE deleted = 0
              AND username = #{username}
            LIMIT 1
            """)
    SysUser findByUsername(@Param("username") String username);

    @Select("""
            SELECT COUNT(*)
            FROM sys_user
            WHERE deleted = 0
              AND username = #{username}
            """)
    int countByUsername(@Param("username") String username);

    @Select("""
            SELECT COUNT(*)
            FROM sys_user
            WHERE deleted = 0
              AND email = #{email}
            """)
    int countByEmail(@Param("email") String email);

    @Update("""
            UPDATE sys_user
            SET password_hash = #{passwordHash},
                password_updated_at = #{passwordUpdatedAt},
                must_change_password = 0
            WHERE id = #{userId}
              AND deleted = 0
            """)
    int updatePassword(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash,
            @Param("passwordUpdatedAt") LocalDateTime passwordUpdatedAt);
}
