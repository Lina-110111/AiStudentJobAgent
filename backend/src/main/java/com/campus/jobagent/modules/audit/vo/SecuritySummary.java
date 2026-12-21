package com.campus.jobagent.modules.audit.vo;

import java.util.List;

/**
 * 安全日志概览（成员2：安全日志页面）。
 *
 * <p>给院系管理员看的"今天有没有异常"的速览：登录成败量、涉及账号数、
 * 失败原因分布、以及短时间内多次失败的来源 IP（撞库 / 暴力破解的典型特征）。
 */
public class SecuritySummary {

    /** 今日登录成功次数。 */
    private Long todaySuccess;

    /** 今日登录失败次数。 */
    private Long todayFailed;

    /** 今日涉及账号数（成功或失败都算，去重）。 */
    private Long todayDistinctAccounts;

    /** 今日写操作失败次数（异常操作）。 */
    private Long todayFailedOperations;

    /** 失败原因分布，按次数倒序，最多 5 条。 */
    private List<FailureReason> failureReasons;

    /** 24 小时内失败次数达到阈值的来源 IP，按次数倒序，最多 5 条。 */
    private List<SuspiciousIp> suspiciousIps;

    public Long getTodaySuccess() {
        return todaySuccess;
    }

    public void setTodaySuccess(Long todaySuccess) {
        this.todaySuccess = todaySuccess;
    }

    public Long getTodayFailed() {
        return todayFailed;
    }

    public void setTodayFailed(Long todayFailed) {
        this.todayFailed = todayFailed;
    }

    public Long getTodayDistinctAccounts() {
        return todayDistinctAccounts;
    }

    public void setTodayDistinctAccounts(Long todayDistinctAccounts) {
        this.todayDistinctAccounts = todayDistinctAccounts;
    }

    public Long getTodayFailedOperations() {
        return todayFailedOperations;
    }

    public void setTodayFailedOperations(Long todayFailedOperations) {
        this.todayFailedOperations = todayFailedOperations;
    }

    public List<FailureReason> getFailureReasons() {
        return failureReasons;
    }

    public void setFailureReasons(List<FailureReason> failureReasons) {
        this.failureReasons = failureReasons;
    }

    public List<SuspiciousIp> getSuspiciousIps() {
        return suspiciousIps;
    }

    public void setSuspiciousIps(List<SuspiciousIp> suspiciousIps) {
        this.suspiciousIps = suspiciousIps;
    }

    /** 失败原因 + 次数。 */
    public static class FailureReason {

        /** 枚举名，如 INVALID_CREDENTIALS；前端翻成中文。 */
        private String reason;

        private Long count;

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public Long getCount() {
            return count;
        }

        public void setCount(Long count) {
            this.count = count;
        }
    }

    /** 可疑来源 IP + 24h 内失败次数 + 关联账号数。 */
    public static class SuspiciousIp {

        private String ipAddress;

        private Long failedCount;

        private Long accountCount;

        public String getIpAddress() {
            return ipAddress;
        }

        public void setIpAddress(String ipAddress) {
            this.ipAddress = ipAddress;
        }

        public Long getFailedCount() {
            return failedCount;
        }

        public void setFailedCount(Long failedCount) {
            this.failedCount = failedCount;
        }

        public Long getAccountCount() {
            return accountCount;
        }

        public void setAccountCount(Long accountCount) {
            this.accountCount = accountCount;
        }
    }
}
