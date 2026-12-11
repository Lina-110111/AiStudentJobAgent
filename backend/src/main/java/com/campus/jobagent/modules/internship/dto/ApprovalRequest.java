package com.campus.jobagent.modules.internship.dto;

import jakarta.validation.constraints.Size;

/**
 * 审批通过 / 退回 / 驳回共用的意见体。
 */
public record ApprovalRequest(
        @Size(max = 500, message = "审批意见不能超过 500 字")
        String comment
) {
}
