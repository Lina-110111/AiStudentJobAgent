package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.StudentProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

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

    @Select("""
            <script>
            SELECT DISTINCT user_id
            FROM student_profile
            WHERE deleted = 0
              AND class_id IN
              <foreach collection="classIds" item="classId"
                       open="(" separator="," close=")">
                #{classId}
              </foreach>
            </script>
            """)
    List<Long> selectUserIdsByClassIds(@Param("classIds") List<Long> classIds);

    @Select("""
            <script>
            SELECT DISTINCT profile.user_id
            FROM student_profile profile
            JOIN org_class class_row ON class_row.id = profile.class_id
            WHERE profile.deleted = 0
              AND class_row.deleted = 0
              AND class_row.college_id IN
              <foreach collection="collegeIds" item="collegeId"
                       open="(" separator="," close=")">
                #{collegeId}
              </foreach>
            </script>
            """)
    List<Long> selectUserIdsByCollegeIds(
            @Param("collegeIds") List<Long> collegeIds);

    @Update("""
            UPDATE student_profile
            SET education = #{education},
                graduation_year = #{graduationYear},
                skills = #{skills},
                job_intention = #{jobIntention}
            WHERE user_id = #{userId}
              AND deleted = 0
            """)
    int updateSelfProfile(
            @Param("userId") Long userId,
            @Param("education") String education,
            @Param("graduationYear") Integer graduationYear,
            @Param("skills") String skills,
            @Param("jobIntention") String jobIntention);

    @Update("""
            UPDATE student_profile
            SET student_no = #{studentNo},
                class_id = #{classId},
                education = #{education},
                graduation_year = #{graduationYear},
                skills = #{skills},
                job_intention = #{jobIntention}
            WHERE user_id = #{userId}
              AND deleted = 0
            """)
    int updateManagedProfile(
            @Param("userId") Long userId,
            @Param("studentNo") String studentNo,
            @Param("classId") Long classId,
            @Param("education") String education,
            @Param("graduationYear") Integer graduationYear,
            @Param("skills") String skills,
            @Param("jobIntention") String jobIntention);
}
