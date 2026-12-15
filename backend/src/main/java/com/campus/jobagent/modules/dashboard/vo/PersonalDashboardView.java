package com.campus.jobagent.modules.dashboard.vo;

import java.util.List;

/**
 * 个人数据统计视图。
 * scopeType 取值：SELF（学生本人）、COUNSELOR（授权班级学生）、COLLEGE_ADMIN（授权院系学生）。
 * 该接口只返回当前登录账号数据范围内的真实数据，不回退全校演示数据。
 */
public record PersonalDashboardView(
        String scopeType,
        String scopeDescription,
        long studentCount,
        PersonalEmploymentView employment,
        List<PersonalModuleStatView> modules,
        String dataMode,
        String notice
) {
}
