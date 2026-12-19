package com.campus.jobagent.modules.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface NotificationOutboxMapper extends BaseMapper<NotificationOutbox> {

    @Select("""
            SELECT * FROM notification_outbox
            WHERE deleted = 0 AND (
                (status = 'PENDING' AND (next_retry_at IS NULL OR next_retry_at <= #{now}))
                OR (status = 'SENDING' AND lease_until IS NOT NULL AND lease_until < #{now})
            )
            ORDER BY id ASC LIMIT #{limit}
            """)
    List<NotificationOutbox> selectDispatchable(@Param("now") LocalDateTime now,
                                                @Param("limit") int limit);

    @Update("""
            UPDATE notification_outbox
            SET status = 'SENDING', publisher_id = #{publisherId},
                lease_until = #{leaseUntil}, updated_at = NOW()
            WHERE id = #{id} AND deleted = 0 AND (
                (status = 'PENDING' AND (next_retry_at IS NULL OR next_retry_at <= #{now}))
                OR (status = 'SENDING' AND lease_until IS NOT NULL AND lease_until < #{now})
            )
            """)
    int claim(@Param("id") Long id,
              @Param("now") LocalDateTime now,
              @Param("leaseUntil") LocalDateTime leaseUntil,
              @Param("publisherId") String publisherId);
}
