package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.auth.entity.AuthLoginLimit;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AuthLoginLimitMapper extends BaseMapper<AuthLoginLimit> {

    @Select("""
            SELECT *
            FROM auth_login_limit
            WHERE subject_type = #{subjectType}
              AND subject_hash = #{subjectHash}
            LIMIT 1
            """)
    AuthLoginLimit findBySubject(
            @Param("subjectType") String subjectType,
            @Param("subjectHash") String subjectHash);

    @Insert("""
            INSERT IGNORE INTO auth_login_limit (
                subject_type,
                subject_hash,
                failure_count,
                window_started_at,
                last_failed_at,
                locked_until,
                created_at,
                updated_at
            )
            VALUES (
                #{subjectType},
                #{subjectHash},
                0,
                #{now},
                #{now},
                NULL,
                #{now},
                #{now}
            )
            """)
    int ensureSubjectRow(
            @Param("subjectType") String subjectType,
            @Param("subjectHash") String subjectHash,
            @Param("now") LocalDateTime now);

    @Select("""
            SELECT *
            FROM auth_login_limit
            WHERE subject_type = #{subjectType}
              AND subject_hash = #{subjectHash}
            LIMIT 1
            FOR UPDATE
            """)
    AuthLoginLimit findBySubjectForUpdate(
            @Param("subjectType") String subjectType,
            @Param("subjectHash") String subjectHash);

    @Update("""
            UPDATE auth_login_limit
            SET failure_count = #{failureCount},
                window_started_at = #{windowStartedAt},
                last_failed_at = #{lastFailedAt},
                locked_until = #{lockedUntil}
            WHERE id = #{id}
            """)
    int updateFailureState(
            @Param("id") Long id,
            @Param("failureCount") int failureCount,
            @Param("windowStartedAt") LocalDateTime windowStartedAt,
            @Param("lastFailedAt") LocalDateTime lastFailedAt,
            @Param("lockedUntil") LocalDateTime lockedUntil);

    @Update("""
            UPDATE auth_login_limit
            SET failure_count = 0,
                window_started_at = #{now},
                last_failed_at = #{now},
                locked_until = NULL
            WHERE subject_type = #{subjectType}
              AND subject_hash = #{subjectHash}
            """)
    int resetSubject(
            @Param("subjectType") String subjectType,
            @Param("subjectHash") String subjectHash,
            @Param("now") LocalDateTime now);
}
