/*
 * 【实时通信与消息队列模块】WebSocket 票据视图
 * 功能：返回握手票据字符串、有效期秒数和连接路径。
 * 逻辑：前端拿到 ticket 后拼成 ws://host/ws/notifications?ticket=xxx 完成握手，票据过期需重新申请。
 */
package com.campus.jobagent.modules.notification.vo;

public record WebSocketTicketView(
        String ticket,
        long expiresIn,
        String path
) {
}
