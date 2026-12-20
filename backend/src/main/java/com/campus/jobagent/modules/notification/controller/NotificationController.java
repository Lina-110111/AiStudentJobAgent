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

    @PostMapping("/ws-ticket")
    public Result<WebSocketTicketView> webSocketTicket(Authentication authentication) {
        return Result.ok(ticketService.issue(
                authentication,
                WebSocketTicketPurpose.NOTIFICATION));
    }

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
