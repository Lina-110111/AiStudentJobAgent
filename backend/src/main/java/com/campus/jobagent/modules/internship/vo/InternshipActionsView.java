package com.campus.jobagent.modules.internship.vo;

/**
 * 当前用户可执行的操作，前端只按布尔值渲染按钮，不在前端判断权限。
 */
public record InternshipActionsView(
        boolean canApprove,
        boolean canReturn,
        boolean canReject,
        boolean canEdit,
        boolean canResubmit,
        boolean canSubmitLog,
        boolean canEvaluate,
        boolean canComplete
) {
}
