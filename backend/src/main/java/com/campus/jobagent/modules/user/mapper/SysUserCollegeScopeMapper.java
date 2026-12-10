package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.SysUserCollegeScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysUserCollegeScopeMapper extends BaseMapper<SysUserCollegeScope> {

    @Select("""
            SELECT college_id
            FROM sys_user_college_scope
            WHERE user_id = #{userId}
            ORDER BY college_id
            """)
    List<Long> selectCollegeIdsByUserId(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT DISTINCT user_id
            FROM sys_user_college_scope
            WHERE college_id IN
            <foreach collection="collegeIds" item="collegeId"
                     open="(" separator="," close=")">
              #{collegeId}
            </foreach>
            </script>
            """)
    List<Long> selectUserIdsByCollegeIds(
            @Param("collegeIds") List<Long> collegeIds);
}
