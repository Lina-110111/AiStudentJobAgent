package com.campus.jobagent.modules.behavior.vo;

/**
 * 事件上报结果：received 为提交条数，accepted 为实际入库条数，
 * duplicated 为命中唯一键被幂等忽略的条数。
 */
public record BehaviorEventAcceptView(
        int received,
        int accepted,
        int duplicated
) {
}
