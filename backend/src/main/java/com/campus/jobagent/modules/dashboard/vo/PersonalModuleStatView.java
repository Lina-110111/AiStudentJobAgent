package com.campus.jobagent.modules.dashboard.vo;

/**
 * 个人数据看板中的单个业务模块统计。
 * count 为 null 且 available=false 表示对应模块数据表尚未接入，不能展示 0 造成误读。
 */
public record PersonalModuleStatView(
        String key,
        String label,
        Long count,
        boolean available,
        String note
) {
}
