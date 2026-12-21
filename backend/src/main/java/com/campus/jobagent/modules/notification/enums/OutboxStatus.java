/*
 * 【实时通信与消息队列模块】Outbox 状态枚举
 * 功能：Outbox 记录的状态机取值。
 * 逻辑：PENDING 待投递、SENDING 已被某实例领取、SENT 已收到 Broker 确认、FAILED 超过最大重试次数。
 */
package com.campus.jobagent.modules.notification.enums;

public enum OutboxStatus {
    PENDING,
    SENDING,
    SENT,
    FAILED
}
