package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.OrgClass;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrgClassMapper extends BaseMapper<OrgClass> {

    @Select("""
            <script>
            SELECT id
            FROM org_class
            WHERE status = 1
              AND deleted = 0
              AND college_id IN
              <foreach collection="collegeIds" item="collegeId"
                       open="(" separator="," close=")">
                #{collegeId}
              </foreach>
            </script>
            """)
    List<Long> selectEnabledIdsByCollegeIds(
            @Param("collegeIds") List<Long> collegeIds);
}
