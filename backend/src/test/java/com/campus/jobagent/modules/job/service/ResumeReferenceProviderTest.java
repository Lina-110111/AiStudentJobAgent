package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.service.ResumeService;
import com.campus.jobagent.modules.resume.vo.ResumeReferenceView;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 简历引用适配器单元测试：确认岗位模块完全走简历模块契约，
 * 并覆盖《简历契约交接说明》的 4 条自测口径。
 */
@ExtendWith(MockitoExtension.class)
class ResumeReferenceProviderTest {

    private static final Long STUDENT_ID = 9L;

    private static final Long RESUME_ID = 2L;

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(STUDENT_ID, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");

    private static final String CONTENT_JSON = "{\"templateCode\":\"CLASSIC\","
            + "\"basic\":{\"name\":\"演示学生\",\"jobIntention\":\"Java后端开发\"},"
            + "\"education\":[{\"school\":\"演示大学\",\"major\":\"计算机\",\"degree\":\"本科\"}],"
            + "\"experience\":[],\"project\":[],"
            + "\"skills\":[\"Java\",\"Spring Boot\"],\"selfEvaluation\":null}";

    @Mock
    private ResumeService resumeService;

    private ResumeReferenceProvider resumeReferenceProvider;

    @BeforeEach
    void setUp() {
        resumeReferenceProvider = new ResumeReferenceProvider(resumeService, new ObjectMapper());
    }

    @Test
    void shouldReturnSnapshotWhenOwnResumeReady() {
        when(resumeService.resolveForCurrentStudent(eq(RESUME_ID), eq(STUDENT_ID)))
                .thenReturn(reference("READY", 31L, 3));

        ResumeReferenceProvider.ResumeSnapshot snapshot =
                resumeReferenceProvider.resolve(RESUME_ID, STUDENT);

        assertEquals(RESUME_ID, snapshot.resumeId());
        assertEquals(31L, snapshot.versionId());
        assertEquals(3, snapshot.versionNo());
        assertNotNull(snapshot.content());
        assertEquals(List.of("Java", "Spring Boot"), snapshot.content().skills());
        assertEquals("简历《Java后端开发简历》第 3 版", snapshot.describe());
    }

    @Test
    void shouldRejectNullResumeId() {
        when(resumeService.resolveForCurrentStudent(eq(null), eq(STUDENT_ID)))
                .thenThrow(new BizException(ResultCode.PARAM_INVALID, "请选择要使用的简历"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(null, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
    }

    @Test
    void shouldRejectUnauthenticatedUser() {
        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, null));

        assertEquals(ResultCode.UNAUTHORIZED, exception.getResultCode());
        verifyNoInteractions(resumeService);
    }

    @Test
    void shouldRejectMissingResume() {
        when(resumeService.resolveForCurrentStudent(eq(999999L), eq(STUDENT_ID)))
                .thenThrow(new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(999999L, STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
    }

    @Test
    void shouldRejectOthersResume() {
        when(resumeService.resolveForCurrentStudent(eq(RESUME_ID), eq(STUDENT_ID)))
                .thenThrow(new BizException(ResultCode.FORBIDDEN, "无权使用他人的简历"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    void shouldRejectDraftResume() {
        when(resumeService.resolveForCurrentStudent(eq(RESUME_ID), eq(STUDENT_ID)))
                .thenThrow(new BizException(ResultCode.CONFLICT, "该简历尚未完成解析"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    @Test
    void shouldFallbackToProfileWhenContentMissing() {
        when(resumeService.resolveForCurrentStudent(eq(RESUME_ID), eq(STUDENT_ID)))
                .thenReturn(new ResumeReferenceView(RESUME_ID, STUDENT_ID, "Java后端开发简历",
                        "READY", 31L, 1, "not-a-json"));

        ResumeReferenceProvider.ResumeSnapshot snapshot =
                resumeReferenceProvider.resolve(RESUME_ID, STUDENT);

        assertEquals(31L, snapshot.versionId());
        assertTrue(snapshot.content() == null);
    }

    private ResumeReferenceView reference(String status, Long versionId, Integer versionNo) {
        return new ResumeReferenceView(RESUME_ID, STUDENT_ID, "Java后端开发简历",
                status, versionId, versionNo, CONTENT_JSON);
    }
}
