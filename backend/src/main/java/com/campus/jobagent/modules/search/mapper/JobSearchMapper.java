package com.campus.jobagent.modules.search.mapper;

import com.campus.jobagent.modules.job.entity.JobPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 全文检索模块只读访问岗位表：原生 SQL 不受 MyBatis-Plus 逻辑删除拦截器影响，
 * 因此可以同时取到已逻辑删除（deleted=1）的记录，用于把删除同步到 ES。
 */
@Mapper
public interface JobSearchMapper {

    @Select("""
            SELECT id, company_id, publisher_id, job_name, job_type, city,
                   education_requirement, salary_min, salary_max, job_description,
                   requirements, deadline, status, created_at, updated_at, deleted
            FROM job_post
            WHERE updated_at >= #{since}
            ORDER BY updated_at ASC, id ASC
            LIMIT #{limit}
            """)
    List<JobPost> selectChangedSince(@Param("since") LocalDateTime since, @Param("limit") int limit);
}
