package com.campus.jobagent.modules.user.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.modules.user.dto.InvitationAcceptRequest;
import com.campus.jobagent.modules.user.service.UserProvisioningService;
import com.campus.jobagent.modules.user.vo.InvitationAcceptView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/invitations")
public class UserInvitationController {

    private final UserProvisioningService provisioningService;

    public UserInvitationController(UserProvisioningService provisioningService) {
        this.provisioningService = provisioningService;
    }

    @PostMapping("/accept")
    public Result<InvitationAcceptView> accept(
            @Valid @RequestBody InvitationAcceptRequest request,
            HttpServletRequest servletRequest) {
        return Result.ok("邀请已接受，账号可以登录", provisioningService.acceptInvitation(
                request, clientIp(servletRequest), userAgent(servletRequest)));
    }

    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        String value = request.getHeader(HttpHeaders.USER_AGENT);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
    }
}
