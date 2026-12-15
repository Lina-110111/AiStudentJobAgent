package com.campus.jobagent.modules.dashboard.mapper;

import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentStatusRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentSummaryRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.IndustryStatRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.MonthlyCountRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.SalaryRangeRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DashboardMapper {

    @Select("""
            <script>
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN employment_status = 'EMPLOYED' THEN 1 ELSE 0 END), 0) AS employedCount,
                   COALESCE(SUM(CASE WHEN employment_status = 'FURTHER_STUDY' THEN 1 ELSE 0 END), 0) AS furtherStudyCount,
                   COALESCE(SUM(CASE WHEN employment_status = 'FLEXIBLE' THEN 1 ELSE 0 END), 0) AS flexibleCount,
                   COALESCE(SUM(CASE WHEN employment_status = 'ENTREPRENEUR' THEN 1 ELSE 0 END), 0) AS entrepreneurCount,
                   COALESCE(SUM(CASE WHEN employment_status = 'UNEMPLOYED' THEN 1 ELSE 0 END), 0) AS unemployedCount,
                   COALESCE(SUM(CASE WHEN verification_status = 'VERIFIED' THEN 1 ELSE 0 END), 0) AS verifiedCount,
                   ROUND(AVG(CASE WHEN salary_amount IS NOT NULL THEN salary_amount END), 2) AS averageSalary
            FROM student_employment_record
            WHERE deleted = 0
            <choose>
                <when test="demoOnly">AND is_demo = 1</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            </script>
            """)
    EmploymentSummaryRow selectSummary(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            <script>
            SELECT employment_status AS employmentStatus, COUNT(*) AS total
            FROM student_employment_record
            WHERE deleted = 0
            <choose>
                <when test="demoOnly">AND is_demo = 1</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            GROUP BY employment_status
            ORDER BY total DESC
            </script>
            """)
    List<EmploymentStatusRow> selectStatusDistribution(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            <script>
            SELECT industry AS industry,
                   COUNT(*) AS total,
                   ROUND(AVG(CASE WHEN salary_amount IS NOT NULL THEN salary_amount END), 2) AS averageSalary
            FROM student_employment_record
            WHERE deleted = 0
              AND industry IS NOT NULL
              AND industry &lt;&gt; ''
            <choose>
                <when test="demoOnly">AND is_demo = 1</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            GROUP BY industry
            ORDER BY total DESC
            LIMIT 10
            </script>
            """)
    List<IndustryStatRow> selectIndustryDistribution(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            <script>
            SELECT CASE
                       WHEN salary_amount &lt; 5000 THEN '5000元以下'
                       WHEN salary_amount &lt; 8000 THEN '5000-7999元'
                       WHEN salary_amount &lt; 10000 THEN '8000-9999元'
                       WHEN salary_amount &lt; 15000 THEN '10000-14999元'
                       ELSE '15000元及以上'
                   END AS rangeLabel,
                   COUNT(*) AS total
            FROM student_employment_record
            WHERE deleted = 0
              AND salary_amount IS NOT NULL
            <choose>
                <when test="demoOnly">AND is_demo = 1</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            GROUP BY rangeLabel
            ORDER BY MIN(salary_amount)
            </script>
            """)
    List<SalaryRangeRow> selectSalaryRanges(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            <script>
            SELECT industry AS industry,
                   COUNT(*) AS total,
                   ROUND(AVG(salary_amount), 2) AS averageSalary
            FROM student_employment_record
            WHERE deleted = 0
              AND industry IS NOT NULL
              AND industry &lt;&gt; ''
              AND salary_amount IS NOT NULL
            <choose>
                <when test="demoOnly">AND is_demo = 1</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            GROUP BY industry
            ORDER BY averageSalary DESC
            LIMIT 8
            </script>
            """)
    List<IndustryStatRow> selectIndustrySalary(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            SELECT COUNT(*)
            FROM information_schema.tables
            WHERE table_schema = DATABASE()
              AND table_name = 'job_application'
            """)
    int countJobApplicationTable();

    @Select("""
            SELECT COUNT(*)
            FROM information_schema.tables
            WHERE table_schema = DATABASE()
              AND table_name = #{tableName}
            """)
    int countTable(@Param("tableName") String tableName);

    @Select("""
            <script>
            SELECT COUNT(DISTINCT user_id)
            FROM student_profile
            WHERE deleted = 0
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    long countStudentsByUserIds(@Param("userIds") List<Long> userIds);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM resume
            WHERE deleted = 0
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    long countResumeByUserIds(@Param("userIds") List<Long> userIds);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM job_application
            WHERE deleted = 0
              AND student_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    long countJobApplicationByUserIds(@Param("userIds") List<Long> userIds);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM interview_session
            WHERE deleted = 0
              AND user_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    long countInterviewByUserIds(@Param("userIds") List<Long> userIds);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM internship_application
            WHERE deleted = 0
              AND student_id IN
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
            </script>
            """)
    long countInternshipByUserIds(@Param("userIds") List<Long> userIds);

    @Select("""
            <script>
            SELECT DATE_FORMAT(COALESCE(applied_at, created_at), '%Y-%m') AS monthLabel,
                   COUNT(*) AS total
            FROM job_application
            WHERE deleted = 0
            <choose>
                <when test="demoOnly">AND 1 = 0</when>
                <otherwise>
                    AND student_id IN
                    <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                        #{userId}
                    </foreach>
                </otherwise>
            </choose>
            <if test="startDate != null">
                AND DATE(COALESCE(applied_at, created_at)) &gt;= #{startDate}
            </if>
            <if test="endDate != null">
                AND DATE(COALESCE(applied_at, created_at)) &lt;= #{endDate}
            </if>
            GROUP BY monthLabel
            ORDER BY monthLabel
            </script>
            """)
    List<MonthlyCountRow> selectJobApplicationTrend(
            @Param("userIds") List<Long> userIds,
            @Param("demoOnly") boolean demoOnly,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            <script>
            SELECT DATE_FORMAT(statistics_date, '%Y-%m') AS monthLabel, COUNT(*) AS total
            FROM student_employment_record
            WHERE deleted = 0
              AND is_demo = 1
            <if test="startDate != null">AND statistics_date &gt;= #{startDate}</if>
            <if test="endDate != null">AND statistics_date &lt;= #{endDate}</if>
            GROUP BY monthLabel
            ORDER BY monthLabel
            </script>
            """)
    List<MonthlyCountRow> selectDemoMonthlyTrend(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
