package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.OrgCounselorClass;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrgCounselorClassMapper extends BaseMapper<OrgCounselorClass> {

    @Select("""
            SELECT class_id
            FROM org_counselor_class
            WHERE counselor_id = #{counselorId}
              AND status = 1
              AND deleted = 0
            ORDER BY class_id
            """)
    List<Long> selectManagedClassIds(@Param("counselorId") Long counselorId);

    @Select("""
            <script>
            SELECT DISTINCT counselor_id
            FROM org_counselor_class
            WHERE status = 1
              AND deleted = 0
              AND class_id IN
              <foreach collection="classIds" item="classId"
                       open="(" separator="," close=")">
                #{classId}
              </foreach>
            </script>
            """)
    List<Long> selectCounselorIdsByClassIds(
            @Param("classIds") List<Long> classIds);
}
