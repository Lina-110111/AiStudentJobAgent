package com.campus.jobagent.modules.notification.websocket.ticket;

import java.time.Duration;
import java.util.Optional;

/** WebSocket 一次性票据存储契约。生产实现必须使用 Redis 原子消费。 */
public interface WebSocketTicketStore {

    boolean save(String ticketIdHash, WebSocketTicketRecord record, Duration ttl);

    Optional<WebSocketTicketRecord> consume(String ticketIdHash);
}
