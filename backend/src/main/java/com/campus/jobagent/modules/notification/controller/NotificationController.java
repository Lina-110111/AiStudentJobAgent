/*
 * 【实时通信与消息队列模块】通知中心 REST 接口
 * 功能：对外提供 /api/v1/notifications：WebSocket 票据签发、通知分页、未读数、ACK 确认、标记已读、运维状态与失败重投。
 * 逻辑：类上统一要求 api.notification.use 权限；ws-ticket 用登录用户换取 60 秒短期票据，避免把登录 token 暴露在 WebSocket URL 上；ops/* 另行要求 api.notification.ops 管理员权限。
 */
package com.campus.jobagent.modules.notification.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.modules.notification.vo.NotificationOpsStatusView;
import com.campus.jobagent.modules.notification.vo.NotificationView;
import com.campus.jobagent.modules.notification.vo.WebSocketTicketView;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasAuthority('api.notification.use')")
public class NotificationController {

    private final NotificationService notificationService;
    private final WebSocketTicketService ticketService;

    public NotificationController(
            NotificationService notificationService,
            WebSocketTicketService ticketService) {
        this.notificationService = notificationService;
        this.ticketService = ticketService;
    }

    /** 用登录态换取 60 秒有效期的 WebSocket 握手票据，避免把登录 token 直接放在 URL 上。 */
    @PostMapping("/ws-ticket")
    public Result<WebSocketTicketView> webSocketTicket(Authentication authentication) {
        return Result.ok(ticketService.issue(
                authentication,
                WebSocketTicketPurpose.NOTIFICATION));
    }

    /** 通知分页，onlyUnread=true 时只返回未读通知。 */
    @GetMapping("/page")
    public Result<PageResult<NotificationView>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(defaultValue = "false") boolean onlyUnread,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(notificationService.page(page, size, onlyUnread, principal));
    }

    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount(@AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(Map.of("count", notificationService.unreadCount(principal)));
    }

    @PostMapping("/{eventId}/ack")
    public Result<Void> acknowledge(@PathVariable String eventId,
                                    @AuthenticationPrincipal JwtPrincipal principal) {
        notificationService.acknowledge(eventId, principal.userId());
        return Result.<Void>ok("通知已确认", null);
    }

    @PostMapping("/{eventId}/read")
    public Result<Void> markRead(@PathVariable String eventId,
                                 @AuthenticationPrincipal JwtPrincipal principal) {
        notificationService.markRead(eventId, principal);
        return Result.<Void>ok("通知已读", null);
    }

    @PostMapping("/read-all")
    public Result<Map<String, Integer>> markAllRead(@AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("全部通知已读", Map.of("count", notificationService.markAllRead(principal)));
    }

    @GetMapping("/ops/status")
    @PreAuthorize("hasAuthority('api.notification.ops')")
    public Result<NotificationOpsStatusView> opsStatus() {
        return Result.ok(notificationService.opsStatus());
    }

    @PostMapping("/ops/retry-failed")
    @PreAuthorize("hasAuthority('api.notification.ops')")
    public Result<Map<String, Integer>> retryFailed(
            @RequestParam(defaultValue = "50") int limit) {
        return Result.ok("失败消息已重新入队", Map.of("count", notificationService.retryFailed(limit)));
    }
}
