package com.campus.jobagent.modules.behavior.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 行为推荐候选岗位查询与推荐结果落库。
 * 只读 job_post / company / job_application / user_behavior_event，
 * 不修改岗位模块的表与 Mapper。
 */
@Mapper
public interface RecommendationMapper {

    @Select("""
            SELECT j.id AS jobId,
                   j.job_name AS jobName,
                   c.company_name AS companyName,
                   j.job_type AS jobType,
                   j.city AS city,
                   j.education_requirement AS educationRequirement,
                   j.salary_min AS salaryMin,
                   j.salary_max AS salaryMax,
                   j.requirements AS requirements,
                   j.created_at AS createdAt,
                   (SELECT COUNT(*)
                      FROM user_behavior_event e
                     WHERE e.target_type = 'JOB'
                       AND e.target_id = CAST(j.id AS CHAR)
                       AND e.event_type IN ('VIEW_JOB', 'CLICK_JOB', 'APPLY_JOB')
                       AND e.event_time >= DATE_SUB(NOW(), INTERVAL 7 DAY)
                   ) AS recentHeat
            FROM job_post j
            LEFT JOIN company c ON c.id = j.company_id
            WHERE j.deleted = 0
              AND j.status = 'PUBLISHED'
              AND (j.deadline IS NULL OR j.deadline >= NOW())
              AND NOT EXISTS (
                    SELECT 1 FROM job_application a
                    WHERE a.job_id = j.id
                      AND a.student_id = #{userId}
                      AND a.deleted = 0
              )
            ORDER BY j.created_at DESC, j.id DESC
            LIMIT 200
            """)
    List<RecommendedJobRow> selectCandidates(@Param("userId") Long userId);

    @Insert("""
            INSERT INTO job_recommendation (
                user_id, job_id, score, strategy,
                match_reasons, feature_summary, batch_no, created_at
            ) VALUES (
                #{userId}, #{jobId}, #{score}, #{strategy},
                #{reasonsJson}, #{featureSummaryJson}, #{batchNo}, NOW(3)
            )
            """)
    int insertRecommendation(@Param("userId") Long userId,
                             @Param("jobId") Long jobId,
                             @Param("score") BigDecimal score,
                             @Param("strategy") String strategy,
                             @Param("reasonsJson") String reasonsJson,
                             @Param("featureSummaryJson") String featureSummaryJson,
                             @Param("batchNo") String batchNo);

    /** 推荐候选岗位投影。 */
    class RecommendedJobRow {
        private Long jobId;
        private String jobName;
        private String companyName;
        private String jobType;
        private String city;
        private String educationRequirement;
        private BigDecimal salaryMin;
        private BigDecimal salaryMax;
        private String requirements;
        private LocalDateTime createdAt;
        private Long recentHeat;

        public Long getJobId() {
            return jobId;
        }

        public void setJobId(Long jobId) {
            this.jobId = jobId;
        }

        public String getJobName() {
            return jobName;
        }

        public void setJobName(String jobName) {
            this.jobName = jobName;
        }

        public String getCompanyName() {
            return companyName;
        }

        public void setCompanyName(String companyName) {
            this.companyName = companyName;
        }

        public String getJobType() {
            return jobType;
        }

        public void setJobType(String jobType) {
            this.jobType = jobType;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getEducationRequirement() {
            return educationRequirement;
        }

        public void setEducationRequirement(String educationRequirement) {
            this.educationRequirement = educationRequirement;
        }

        public BigDecimal getSalaryMin() {
            return salaryMin;
        }

        public void setSalaryMin(BigDecimal salaryMin) {
            this.salaryMin = salaryMin;
        }

        public BigDecimal getSalaryMax() {
            return salaryMax;
        }

        public void setSalaryMax(BigDecimal salaryMax) {
            this.salaryMax = salaryMax;
        }

        public String getRequirements() {
            return requirements;
        }

        public void setRequirements(String requirements) {
            this.requirements = requirements;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }

        public Long getRecentHeat() {
            return recentHeat;
        }

        public void setRecentHeat(Long recentHeat) {
            this.recentHeat = recentHeat;
        }
    }
}
