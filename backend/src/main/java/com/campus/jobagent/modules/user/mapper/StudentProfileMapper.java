package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StudentProfileMapper extends BaseMapper<StudentProfile> {

    @Select("""
            SELECT *
            FROM student_profile
            WHERE user_id = #{userId}
              AND deleted = 0
            LIMIT 1
            """)
    StudentProfile selectByUserId(@Param("userId") Long userId);
}
