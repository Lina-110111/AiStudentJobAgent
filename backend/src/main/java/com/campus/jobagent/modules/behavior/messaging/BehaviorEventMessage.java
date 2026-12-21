package com.campus.jobagent.modules.behavior.messaging;

/**
 * 行为事件在 Kafka 管道中的消息体。
 * 不含 userId 之外的身份信息；userId 由采集接口从 JWT 解析后写入。
 */
public record BehaviorEventMessage(
        String eventId,
        Long userId,
        String eventType,
        String targetType,
        String targetId,
        String keyword,
        String city,
        String jobType,
        String source
) {
}
