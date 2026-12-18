package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.modules.user.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("""
            <script>
            SELECT *
            FROM sys_user
            WHERE deleted = 0
              AND id IN
              <foreach collection="accessibleUserIds" item="userId"
                       open="(" separator="," close=")">
                #{userId}
              </foreach>
              <if test="username != null and username != ''">
                AND username LIKE CONCAT('%', #{username}, '%')
              </if>
              <if test="realName != null and realName != ''">
                AND real_name LIKE CONCAT('%', #{realName}, '%')
              </if>
              <if test="email != null and email != ''">
                AND email LIKE CONCAT('%', #{email}, '%')
              </if>
              <if test="phone != null and phone != ''">
                AND phone LIKE CONCAT('%', #{phone}, '%')
              </if>
              <if test="status != null">
                AND status = #{status}
              </if>
              <if test="roleCode != null and roleCode != ''">
                AND EXISTS (
                    SELECT 1
                    FROM sys_user_role user_role
                    JOIN sys_role role_row ON role_row.id = user_role.role_id
                    WHERE user_role.user_id = sys_user.id
                      AND role_row.role_code = #{roleCode}
                      AND role_row.deleted = 0
                )
              </if>
            ORDER BY created_at DESC, id DESC
            </script>
            """)
    IPage<SysUser> selectAdminPage(
            Page<SysUser> page,
            @Param("accessibleUserIds") List<Long> accessibleUserIds,
            @Param("username") String username,
            @Param("realName") String realName,
            @Param("email") String email,
            @Param("phone") String phone,
            @Param("roleCode") String roleCode,
            @Param("status") Integer status);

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

    @Update("""
            UPDATE sys_user
            SET password_hash = #{passwordHash},
                password_updated_at = #{passwordUpdatedAt},
                must_change_password = 0,
                status = 1
            WHERE id = #{userId}
              AND status = 0
              AND deleted = 0
            """)
    int activateInvitedUser(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash,
            @Param("passwordUpdatedAt") LocalDateTime passwordUpdatedAt);

    @Update("""
            UPDATE sys_user
            SET real_name = #{realName},
                phone = #{phone}
            WHERE id = #{userId}
              AND deleted = 0
            """)
    int updateManagedProfile(
            @Param("userId") Long userId,
            @Param("realName") String realName,
            @Param("phone") String phone);

    @Update("""
            UPDATE sys_user
            SET status = #{status}
            WHERE id = #{userId}
              AND deleted = 0
            """)
    int updateStatus(
            @Param("userId") Long userId,
            @Param("status") Integer status);

    @Update("""
            UPDATE sys_user
            SET password_hash = #{passwordHash},
                password_updated_at = #{passwordUpdatedAt},
                must_change_password = 1
            WHERE id = #{userId}
              AND deleted = 0
            """)
    int resetPassword(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash,
            @Param("passwordUpdatedAt") LocalDateTime passwordUpdatedAt);

    @Select("""
            SELECT COUNT(DISTINCT user_row.id)
            FROM sys_user user_row
            JOIN sys_user_role user_role ON user_role.user_id = user_row.id
            JOIN sys_role role_row ON role_row.id = user_role.role_id
            WHERE role_row.role_code = #{roleCode}
              AND role_row.status = 1
              AND role_row.deleted = 0
              AND user_row.status = 1
              AND user_row.deleted = 0
            """)
    int countActiveUsersWithRole(@Param("roleCode") String roleCode);

    @Select("""
            SELECT id
            FROM sys_user
            WHERE deleted = 0
            ORDER BY id
            """)
    List<Long> selectAllNonDeletedIds();
}
