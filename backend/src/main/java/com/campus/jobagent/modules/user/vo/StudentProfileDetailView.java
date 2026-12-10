package com.campus.jobagent.modules.user.vo;

public record StudentProfileDetailView(
        String studentNo,
        Long classId,
        String education,
        Integer graduationYear,
        String skills,
        String jobIntention
) {
}
