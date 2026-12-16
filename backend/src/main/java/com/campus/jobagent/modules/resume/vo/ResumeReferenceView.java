package com.campus.jobagent.modules.resume.vo;

/**
 * 跨模块简历引用视图（成员3 岗位匹配 / 投递使用）。
 *
 * <p>只暴露定位一条简历所必需的最小字段：归属学生、状态、最新版本号与版本 ID，以及该版本的
 * 结构化内容 JSON。调用方只应保存 {@code resumeId + versionId} 作为快照引用，不复制简历大字段，
 * 也不应直接读取简历上传文件或复用本模块解析器。</p>
 *
 * <p>由 {@code ResumeService#resolveForCurrentStudent(Long, Long)} 返回，该方法已校验逻辑删除、
 * 归属、{@code READY} 状态与版本是否存在。</p>
 */
public record ResumeReferenceView(
        Long resumeId,
        Long userId,
        String title,
        String status,
        Long versionId,
        Integer versionNo,
        String contentJson
) {
}