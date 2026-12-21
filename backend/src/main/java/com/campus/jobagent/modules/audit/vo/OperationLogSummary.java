package com.campus.jobagent.modules.audit.vo;

/**
 * 操作日志中心顶部统计（成员2：文件安全与日志）。
 */
public class OperationLogSummary {

    /** 累计日志条数。 */
    private Long totalAll;

    /** 今日操作条数。 */
    private Long todayTotal;

    /** 今日失败条数。 */
    private Long todayFailed;

    /** 今日平均耗时（毫秒，保留 1 位小数）。 */
    private Double todayAvgCostMs;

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

    public Double getTodayAvgCostMs() {
        return todayAvgCostMs;
    }

    public void setTodayAvgCostMs(Double todayAvgCostMs) {
        this.todayAvgCostMs = todayAvgCostMs;
    }
}
