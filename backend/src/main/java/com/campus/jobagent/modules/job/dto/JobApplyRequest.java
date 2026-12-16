package com.campus.jobagent.modules.job.dto;

/**
 * 岗位申请请求。resumeId 必填，必须是当前学生本人状态为 READY 的简历，
 * 投递时会把该简历的当前版本固定到申请记录上。
 */
public record JobApplyRequest(Long resumeId) {
}
