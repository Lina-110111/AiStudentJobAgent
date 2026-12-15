package com.campus.jobagent.modules.internship.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读查询公共表 org_counselor_class，用于按学生班级解析负责辅导员，不修改该表结构。
 */
@Mapper
public interface CounselorClassMapper {

    @Select("""
            SELECT counselor_id
            FROM org_counselor_class
            WHERE class_id = #{classId}
              AND status = 1
              AND deleted = 0
            ORDER BY id
            LIMIT 1
            """)
    Long selectCounselorIdByClassId(@Param("classId") Long classId);

    @Select("""
            SELECT COUNT(*)
            FROM org_counselor_class
            WHERE class_id = #{classId}
              AND status = 1
              AND deleted = 0
            """)
    long countByClassId(@Param("classId") Long classId);
}
