package com.campus.jobagent.modules.job.dto;

/**
 * 岗位匹配请求。传入 resumeId 时优先使用该简历的内容进行匹配，
 * 不传则退回学生个人档案。
 */
public record JobMatchRequest(Long resumeId) {
}
