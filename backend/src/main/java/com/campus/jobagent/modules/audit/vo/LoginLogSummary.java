package com.campus.jobagent.modules.audit.vo;

/**
 * 登录日志顶部统计（成员2：文件安全与日志）。
 *
 * <p>口径与可见范围同步：管理员 / 辅导员看全量，企业 HR、学生只看自己账号，
 * 避免学生通过统计数字反推全校登录量。
 */
public class LoginLogSummary {

    /** 可见范围内登录记录总条数。 */
    private Long totalAll;

    /** 今日登录次数（成功 + 失败）。 */
    private Long todayTotal;

    /** 今日登录失败次数。 */
    private Long todayFailed;

    /** 今日出现过的账号数（去重）。 */
    private Long todayDistinctUsers;

    public Long getTotalAll() {
        return totalAll;
    }

    public void setTotalAll(Long totalAll) {
        this.totalAll = totalAll;
    }

    public Long getTodayTotal() {
        return todayTotal;
    }

    public void setTodayTotal(Long todayTotal) {
        this.todayTotal = todayTotal;
    }

    public Long getTodayFailed() {
        return todayFailed;
    }

    public void setTodayFailed(Long todayFailed) {
        this.todayFailed = todayFailed;
    }

    public Long getTodayDistinctUsers() {
        return todayDistinctUsers;
    }

    public void setTodayDistinctUsers(Long todayDistinctUsers) {
        this.todayDistinctUsers = todayDistinctUsers;
    }
}
