package com.campus.jobagent.modules.search.mapper;

import com.campus.jobagent.modules.policy.entity.EmploymentPolicy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 全文检索模块只读访问政策表：原生 SQL 不受 MyBatis-Plus 逻辑删除拦截器影响，
 * 因此可以同时取到已逻辑删除（deleted=1）的记录，用于把删除同步到 ES。
 */
@Mapper
public interface PolicySearchMapper {

    @Select("""
            SELECT id, category_id, title, issuing_department, publish_date, content,
                   source_url, status, data_source, created_at, updated_at, deleted
            FROM employment_policy
            WHERE updated_at >= #{since}
            ORDER BY updated_at ASC, id ASC
            LIMIT #{limit}
            """)
    List<EmploymentPolicy> selectChangedSince(@Param("since") LocalDateTime since, @Param("limit") int limit);
}
