package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.auth.entity.AuthTokenSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AuthTokenSessionMapper extends BaseMapper<AuthTokenSession> {

    @Select("""
            SELECT *
            FROM auth_token_session
            WHERE jti_hash = #{jtiHash}
            LIMIT 1
            """)
    AuthTokenSession findByJtiHash(@Param("jtiHash") String jtiHash);

    @Select("""
            SELECT *
            FROM auth_token_session
            WHERE jti_hash = #{jtiHash}
              AND revoked_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP(3)
            LIMIT 1
            """)
    AuthTokenSession findActiveByJtiHash(@Param("jtiHash") String jtiHash);

    @Update("""
            UPDATE auth_token_session
            SET revoked_at = #{revokedAt},
                revoke_reason = #{revokeReason}
            WHERE id = #{sessionId}
              AND revoked_at IS NULL
            """)
    int revokeById(
            @Param("sessionId") Long sessionId,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revokeReason") String revokeReason);

    @Update("""
            UPDATE auth_token_session
            SET revoked_at = #{revokedAt},
                revoke_reason = #{revokeReason}
            WHERE user_id = #{userId}
              AND revoked_at IS NULL
            """)
    int revokeAllByUserId(
            @Param("userId") Long userId,
            @Param("revokedAt") LocalDateTime revokedAt,
            @Param("revokeReason") String revokeReason);
}
