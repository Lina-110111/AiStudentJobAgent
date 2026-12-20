package com.campus.jobagent.modules.behavior.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.behavior.service.RealtimeScreenService;
import com.campus.jobagent.modules.behavior.vo.RealtimeSnapshotView;
import com.campus.jobagent.modules.notification.vo.WebSocketTicketView;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketService;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 实时数据大屏接口（成员6）。
 * 快照接口供首次加载与 HTTP 兜底轮询；ws-ticket 用于复用通知模块
 * 已放行的 /ws/notifications WebSocket 端点接收 DASHBOARD_SNAPSHOT 推送。
 * 数据范围由 DataScopeService 强制。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class RealtimeScreenController {

    private final RealtimeScreenService realtimeScreenService;
    private final WebSocketTicketService ticketService;

    public RealtimeScreenController(RealtimeScreenService realtimeScreenService,
                                    WebSocketTicketService ticketService) {
        this.realtimeScreenService = realtimeScreenService;
        this.ticketService = ticketService;
    }

    @GetMapping("/realtime/snapshot")
    @PreAuthorize("hasAuthority('api.dashboard.realtime')")
    public Result<RealtimeSnapshotView> snapshot(
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(realtimeScreenService.snapshot(principal.userId()));
    }

    @PostMapping("/ws-ticket")
    @PreAuthorize("hasAuthority('api.dashboard.wsTicket')")
    public Result<WebSocketTicketView> webSocketTicket(Authentication authentication) {
        return Result.ok(ticketService.issue(
                authentication,
                WebSocketTicketPurpose.DASHBOARD));
    }
}
