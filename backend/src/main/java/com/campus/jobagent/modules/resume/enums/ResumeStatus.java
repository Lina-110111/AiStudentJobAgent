package com.campus.jobagent.modules.resume.enums;

/**
 * 简历业务状态。
 * DRAFT：已上传但尚未解析成功，或解析失败待重试；
 * READY：已解析或已在线保存，可直接用于岗位投递。
 */
public enum ResumeStatus {
    DRAFT,
    READY
}