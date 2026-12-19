package com.campus.jobagent.modules.behavior.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.behavior.dto.BehaviorEventBatchRequest;
import com.campus.jobagent.modules.behavior.service.BehaviorEventService;
import com.campus.jobagent.modules.behavior.vo.BehaviorEventAcceptView;
import com.campus.jobagent.modules.behavior.vo.UserFeatureView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户行为采集与实时特征查询。
 * 用户身份只取自 JwtPrincipal，请求体不接受 userId。
 */
@RestController
@RequestMapping("/api/v1/behavior")
public class BehaviorController {

    private final BehaviorEventService behaviorEventService;

    public BehaviorController(BehaviorEventService behaviorEventService) {
        this.behaviorEventService = behaviorEventService;
    }

    @PostMapping("/events")
    @PreAuthorize("hasAuthority('api.behavior.event')")
    public Result<BehaviorEventAcceptView> reportEvents(
            @Valid @RequestBody BehaviorEventBatchRequest request,
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("行为事件已接收",
                behaviorEventService.recordEvents(principal.userId(), request));
    }

    @GetMapping("/features/me")
    @PreAuthorize("hasAuthority('api.behavior.features')")
    public Result<List<UserFeatureView>> myFeatures(
            @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(behaviorEventService.listMyFeatures(principal.userId()));
    }
}
