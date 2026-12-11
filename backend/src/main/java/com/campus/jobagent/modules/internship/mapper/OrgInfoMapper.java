package com.campus.jobagent.modules.internship.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读查询公共表 org_class / org_college，用于详情页展示班级与院系名称。
 */
@Mapper
public interface OrgInfoMapper {

    @Select("""
            SELECT class_row.class_name AS className,
                   college_row.college_name AS collegeName
            FROM org_class class_row
            LEFT JOIN org_college college_row
                   ON college_row.id = class_row.college_id
                  AND college_row.deleted = 0
            WHERE class_row.id = #{classId}
              AND class_row.deleted = 0
            """)
    OrgInfoRow selectOrgInfo(@Param("classId") Long classId);

    /**
     * 班级与院系名称投影。
     */
    class OrgInfoRow {

        private String className;

        private String collegeName;

        public String getClassName() {
            return className;
        }

        public void setClassName(String className) {
            this.className = className;
        }

        public String getCollegeName() {
            return collegeName;
        }

        public void setCollegeName(String collegeName) {
            this.collegeName = collegeName;
        }
    }
}
