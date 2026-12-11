package com.campus.jobagent.modules.job.dto;

/**
 * 岗位申请请求。简历模块尚未合并时 resumeId 可以为空。
 */
public record JobApplyRequest(Long resumeId) {
}
