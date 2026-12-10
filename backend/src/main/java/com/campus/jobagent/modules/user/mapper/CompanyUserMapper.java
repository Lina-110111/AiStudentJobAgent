package com.campus.jobagent.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.user.entity.CompanyUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CompanyUserMapper extends BaseMapper<CompanyUser> {

    @Select("""
            SELECT company_id
            FROM company_user
            WHERE user_id = #{userId}
              AND status = 1
              AND deleted = 0
            ORDER BY company_id
            """)
    List<Long> selectCompanyIdsByUserId(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT DISTINCT user_id
            FROM company_user
            WHERE status = 1
              AND deleted = 0
              AND company_id IN
              <foreach collection="companyIds" item="companyId"
                       open="(" separator="," close=")">
                #{companyId}
              </foreach>
            </script>
            """)
    List<Long> selectUserIdsByCompanyIds(
            @Param("companyIds") List<Long> companyIds);
}
