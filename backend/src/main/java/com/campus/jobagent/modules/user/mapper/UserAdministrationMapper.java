package com.campus.jobagent.modules.user.mapper;

import com.campus.jobagent.modules.user.mapper.projection.ScopeOptionRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserAdministrationMapper {

    @Select("""
            SELECT id, CONCAT(class_name, '（', class_code, '）') AS name
            FROM org_class
            WHERE status = 1 AND deleted = 0
            ORDER BY id
            """)
    List<ScopeOptionRow> selectClassOptions();

    @Select("""
            SELECT id, CONCAT(college_name, '（', college_code, '）') AS name
            FROM org_college
            WHERE status = 1 AND deleted = 0
            ORDER BY id
            """)
    List<ScopeOptionRow> selectCollegeOptions();

    @Select("""
            SELECT id, CONCAT(company_name, '（', company_code, '）') AS name
            FROM company
            WHERE status = 1 AND deleted = 0
            ORDER BY id
            """)
    List<ScopeOptionRow> selectCompanyOptions();

    @Delete("DELETE FROM org_counselor_class WHERE counselor_id = #{userId}")
    int deleteCounselorClasses(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO org_counselor_class
                (counselor_id, class_id, status, deleted)
            VALUES (#{userId}, #{classId}, 1, 0)
            """)
    int insertCounselorClass(@Param("userId") Long userId, @Param("classId") Long classId);

    @Delete("DELETE FROM company_user WHERE user_id = #{userId}")
    int deleteCompanyUsers(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO company_user
                (company_id, user_id, position_name, status, deleted)
            VALUES (#{companyId}, #{userId}, '企业成员', 1, 0)
            """)
    int insertCompanyUser(@Param("userId") Long userId, @Param("companyId") Long companyId);

    @Delete("DELETE FROM sys_user_college_scope WHERE user_id = #{userId}")
    int deleteCollegeScopes(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO sys_user_college_scope (user_id, college_id)
            VALUES (#{userId}, #{collegeId})
            """)
    int insertCollegeScope(@Param("userId") Long userId, @Param("collegeId") Long collegeId);
}
