package com.campus.jobagent.modules.policy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.policy.entity.EmploymentPolicy;
import com.campus.jobagent.modules.policy.mapper.projection.CategoryCountRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface EmploymentPolicyMapper extends BaseMapper<EmploymentPolicy> {

    @Select("""
            SELECT category_id AS categoryId, COUNT(*) AS total
            FROM employment_policy
            WHERE deleted = 0
              AND status = 'PUBLISHED'
            GROUP BY category_id
            """)
    List<CategoryCountRow> selectPublishedCountByCategory();
}
