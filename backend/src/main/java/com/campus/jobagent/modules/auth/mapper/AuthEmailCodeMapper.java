package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.auth.entity.AuthEmailCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AuthEmailCodeMapper extends BaseMapper<AuthEmailCode> {

    @Select("""
            SELECT *
            FROM auth_email_code
            WHERE email_hash = #{emailHash}
              AND purpose = #{purpose}
              AND consumed_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP(3)
            ORDER BY sent_at DESC, id DESC
            LIMIT 1
            """)
    AuthEmailCode findLatestUsable(
            @Param("emailHash") String emailHash,
            @Param("purpose") String purpose);

    @Select("""
            SELECT *
            FROM auth_email_code
            WHERE email_hash = #{emailHash}
              AND purpose = #{purpose}
            ORDER BY sent_at DESC, id DESC
            LIMIT 1
            """)
    AuthEmailCode findLatestByEmailAndPurpose(
            @Param("emailHash") String emailHash,
            @Param("purpose") String purpose);

    @Select("""
            SELECT COUNT(*)
            FROM auth_email_code
            WHERE email_hash = #{emailHash}
              AND purpose = #{purpose}
              AND sent_at >= #{since}
            """)
    int countSentByEmailSince(
            @Param("emailHash") String emailHash,
            @Param("purpose") String purpose,
            @Param("since") LocalDateTime since);

    @Select("""
            SELECT COUNT(*)
            FROM auth_email_code
            WHERE requester_ip_hash = #{requesterIpHash}
              AND sent_at >= #{since}
            """)
    int countSentByRequesterIpSince(
            @Param("requesterIpHash") String requesterIpHash,
            @Param("since") LocalDateTime since);

    @Update("""
            UPDATE auth_email_code
            SET consumed_at = CASE
                    WHEN #{consume} = TRUE OR attempt_count + 1 >= max_attempts
                        THEN CURRENT_TIMESTAMP(3)
                    ELSE consumed_at
                END,
                attempt_count = attempt_count + 1
            WHERE id = #{id}
              AND consumed_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP(3)
              AND attempt_count < max_attempts
            """)
    int recordAttempt(@Param("id") Long id, @Param("consume") boolean consume);
}
