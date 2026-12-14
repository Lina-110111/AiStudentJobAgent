package com.campus.jobagent.modules.resume.dto;

/**
 * 简历列表查询参数。学生查询本人简历；辅导员与院系管理员必须指定 studentId。
 */
public class ResumeQuery {

    private String keyword;

    private Long studentId;

    private long page = 1;

    private long size = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public long getPage() {
        return page < 1 ? 1 : page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        if (size < 1) {
            return 10;
        }
        return Math.min(size, 100);
    }

    public void setSize(long size) {
        this.size = size;
    }
}