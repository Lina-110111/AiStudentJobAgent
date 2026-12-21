/*
 * 【实时通信与消息队列模块】Outbox 自定义 SQL Mapper
 * 功能：提供“扫描可投递记录”和“租约内原子领取”两条关键 SQL。
 * 逻辑：selectDispatchable 按 id 升序取到期的 PENDING 记录和租约已过期的 SENDING 记录；claim 用条件更新把状态改为 SENDING 并写入租约，保证同一条记录不会被两个实例同时发送。
 */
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

    /** 取出到期的待投递记录，以及租约已过期的发送中记录（其它实例可能已宕机），按 id 升序保证发送顺序。 */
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

    /** 原子领取：只有仍处于 PENDING 或租约已过期的记录才能被改为 SENDING，返回 1 表示本实例抢到了这条记录。 */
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
