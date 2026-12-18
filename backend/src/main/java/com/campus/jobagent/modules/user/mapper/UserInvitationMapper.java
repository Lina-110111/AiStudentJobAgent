package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysUserInvitation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface UserInvitationMapper extends BaseMapper<SysUserInvitation> {

    @Select("""
            SELECT *
            FROM sys_user_invitation
            WHERE token_hash = #{tokenHash}
              AND deleted = 0
            LIMIT 1
            FOR UPDATE
            """)
    SysUserInvitation selectForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    @Update("""
            UPDATE sys_user_invitation
            SET status = 'USED',
                used_at = #{usedAt}
            WHERE id = #{id}
              AND status = 'ACTIVE'
              AND deleted = 0
            """)
    int markUsed(@Param("id") Long id, @Param("usedAt") LocalDateTime usedAt);
}
