package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.auth.entity.AuthCaptchaChallenge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AuthCaptchaChallengeMapper extends BaseMapper<AuthCaptchaChallenge> {

    @Select("""
            SELECT *
            FROM auth_captcha_challenge
            WHERE challenge_id = #{challengeId}
              AND consumed_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP(3)
            LIMIT 1
            """)
    AuthCaptchaChallenge findUsableByChallengeId(@Param("challengeId") String challengeId);

    @Update("""
            UPDATE auth_captcha_challenge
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

    @Update("""
            UPDATE auth_captcha_challenge
            SET consumed_at = CASE
                    WHEN #{consume} = TRUE OR attempt_count + 1 >= max_attempts
                        THEN CURRENT_TIMESTAMP(3)
                    ELSE consumed_at
                END,
                attempt_count = attempt_count + 1
            WHERE challenge_id = #{challengeId}
              AND consumed_at IS NULL
              AND expires_at > CURRENT_TIMESTAMP(3)
              AND attempt_count < max_attempts
            """)
    int recordAttemptByChallengeId(@Param("challengeId") String challengeId,
                                   @Param("consume") boolean consume);
}
