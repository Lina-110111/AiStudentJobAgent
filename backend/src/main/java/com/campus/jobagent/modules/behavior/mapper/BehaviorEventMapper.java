package com.campus.jobagent.modules.behavior.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 行为事件与实时兴趣特征的读写 Mapper。
 * 只操作成员6自己的 user_behavior_event / user_interest_feature 表，
 * 岗位信息只读 job_post。
 */
@Mapper
public interface BehaviorEventMapper {

    @Insert("""
            INSERT IGNORE INTO user_behavior_event (
                event_id, user_id, event_type, target_type, target_id,
                keyword, city, job_type, source, session_id, metadata,
                event_time, is_demo, created_at
            ) VALUES (
                #{eventId}, #{userId}, #{eventType}, #{targetType}, #{targetId},
                #{keyword}, #{city}, #{jobType}, #{source}, #{sessionId}, #{metadata},
                NOW(), 0, NOW()
            )
            """)
    int insertIgnore(@Param("eventId") String eventId,
                     @Param("userId") Long userId,
                     @Param("eventType") String eventType,
                     @Param("targetType") String targetType,
                     @Param("targetId") String targetId,
                     @Param("keyword") String keyword,
                     @Param("city") String city,
                     @Param("jobType") String jobType,
                     @Param("source") String source,
                     @Param("sessionId") String sessionId,
                     @Param("metadata") String metadata);

    @Select("""
            SELECT job_type AS jobType, city AS city
            FROM job_post
            WHERE id = #{jobId} AND deleted = 0
            LIMIT 1
            """)
    JobMetaRow selectJobMeta(@Param("jobId") Long jobId);

    @Insert("""
            INSERT INTO user_interest_feature (
                user_id, feature_dim, feature_value,
                weight, event_count, last_event_time
            ) VALUES (
                #{userId}, #{dim}, #{value},
                #{weight}, 1, NOW()
            )
            ON DUPLICATE KEY UPDATE
                weight = weight + VALUES(weight),
                event_count = event_count + 1,
                last_event_time = NOW()
            """)
    int upsertFeature(@Param("userId") Long userId,
                      @Param("dim") String dim,
                      @Param("value") String value,
                      @Param("weight") double weight);

    @Insert("""
            INSERT IGNORE INTO behavior_consume_log (event_id, consumer_name, consumed_at)
            VALUES (#{eventId}, #{consumerName}, NOW())
            """)
    int insertConsumeLog(@Param("eventId") String eventId,
                         @Param("consumerName") String consumerName);

    @Select("""
            SELECT feature_dim AS dim,
                   feature_value AS value,
                   weight AS weight,
                   event_count AS eventCount,
                   last_event_time AS lastEventTime
            FROM user_interest_feature
            WHERE user_id = #{userId}
            ORDER BY feature_dim, weight DESC, id DESC
            """)
    List<FeatureRow> selectFeatures(@Param("userId") Long userId);

    /** 岗位类型/城市补全用投影。 */
    class JobMetaRow {
        private String jobType;
        private String city;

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
    }

    /** 兴趣特征投影。 */
    class FeatureRow {
        private String dim;
        private String value;
        private java.math.BigDecimal weight;
        private Integer eventCount;
        private LocalDateTime lastEventTime;

        public String getDim() {
            return dim;
        }

        public void setDim(String dim) {
            this.dim = dim;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }

        public java.math.BigDecimal getWeight() {
            return weight;
        }

        public void setWeight(java.math.BigDecimal weight) {
            this.weight = weight;
        }

        public Integer getEventCount() {
            return eventCount;
        }

        public void setEventCount(Integer eventCount) {
            this.eventCount = eventCount;
        }

        public LocalDateTime getLastEventTime() {
            return lastEventTime;
        }

        public void setLastEventTime(LocalDateTime lastEventTime) {
            this.lastEventTime = lastEventTime;
        }
    }
}
