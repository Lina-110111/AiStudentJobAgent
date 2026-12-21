/*
 * 【实时通信与消息队列模块】通知消息 Mapper
 * 功能：通知消息表的基础增删改查。
 * 逻辑：分页、未读数、补发列表等条件查询在 NotificationService 中拼装，Mapper 保持通用。
 */
package com.campus.jobagent.modules.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.notification.entity.NotificationMessage;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationMessageMapper extends BaseMapper<NotificationMessage> {
}
