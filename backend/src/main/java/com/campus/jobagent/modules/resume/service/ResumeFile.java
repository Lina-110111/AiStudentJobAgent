package com.campus.jobagent.modules.resume.service;

import org.springframework.core.io.Resource;

/**
 * 简历原文件读取结果，用于在线预览与下载。
 */
public record ResumeFile(Resource resource, String fileName, String fileType) {
}