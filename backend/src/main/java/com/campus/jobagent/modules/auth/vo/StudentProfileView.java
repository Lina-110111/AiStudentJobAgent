package com.campus.jobagent.modules.auth.vo;

public record StudentProfileView(
        Long userId,
        String studentNo,
        Long classId,
        String education,
        Integer graduationYear,
        String skills,
        String jobIntention
) {
}
