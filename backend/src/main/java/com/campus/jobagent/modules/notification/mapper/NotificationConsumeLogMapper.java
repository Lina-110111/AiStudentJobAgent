/*
 * 【实时通信与消息队列模块】消费幂等日志 Mapper
 * 功能：消费日志的增查入口。
 * 逻辑：只用 BaseMapper 的 insert，靠唯一键冲突实现消费端幂等判断。
 */
package com.campus.jobagent.modules.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.notification.entity.NotificationConsumeLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationConsumeLogMapper extends BaseMapper<NotificationConsumeLog> {
}
