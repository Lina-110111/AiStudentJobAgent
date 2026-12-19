package com.campus.jobagent.modules.behavior.enums;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;

import java.util.Set;

/**
 * 已明确的用户行为类型。
 * 只有白名单内的事件类型可以入库，避免前端任意写入脏类型污染统计与特征。
 */
public final class BehaviorEventType {

    public static final String PAGE_VIEW = "PAGE_VIEW";
    public static final String VIEW_JOB = "VIEW_JOB";
    public static final String CLICK_JOB = "CLICK_JOB";
    public static final String SEARCH_JOB = "SEARCH_JOB";
    public static final String APPLY_JOB = "APPLY_JOB";
    public static final String VIEW_POLICY = "VIEW_POLICY";
    public static final String VIEW_DASHBOARD = "VIEW_DASHBOARD";

    private static final Set<String> ALLOWED = Set.of(
            PAGE_VIEW, VIEW_JOB, CLICK_JOB, SEARCH_JOB,
            APPLY_JOB, VIEW_POLICY, VIEW_DASHBOARD);

    private BehaviorEventType() {
    }

    public static boolean isAllowed(String type) {
        return type != null && ALLOWED.contains(type.trim().toUpperCase());
    }

    public static String normalize(String type) {
        if (!isAllowed(type)) {
            throw new BizException(ResultCode.PARAM_INVALID, "不支持的行为类型: " + type);
        }
        return type.trim().toUpperCase();
    }

    /**
     * 特征累积权重：越接近转化（投递）权重越高。
     */
    public static double weightOf(String type) {
        return switch (type) {
            case APPLY_JOB -> 5.0;
            case SEARCH_JOB -> 3.0;
            case CLICK_JOB -> 2.0;
            case VIEW_JOB, VIEW_POLICY, VIEW_DASHBOARD -> 1.0;
            default -> 0.3;
        };
    }
}
