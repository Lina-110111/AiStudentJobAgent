package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.service.ResumeService;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 简历引用适配器单元测试，覆盖交接说明中的 4 条自测口径。
 */
@ExtendWith(MockitoExtension.class)
class ResumeReferenceProviderTest {

    private static final Long STUDENT_ID = 9L;

    private static final Long RESUME_ID = 2L;

    private static final JwtPrincipal STUDENT =
            new JwtPrincipal(STUDENT_ID, "student_demo", "STUDENT", List.of("STUDENT"), "test-jti");

    @Mock
    private ResumeService resumeService;

    @InjectMocks
    private ResumeReferenceProvider resumeReferenceProvider;

    @Test
    void shouldReturnSnapshotWhenOwnResumeReady() {
        when(resumeService.getResume(eq(RESUME_ID), any()))
                .thenReturn(detail(RESUME_ID, STUDENT_ID, "READY", 3));

        ResumeReferenceProvider.ResumeSnapshot snapshot =
                resumeReferenceProvider.resolve(RESUME_ID, STUDENT);

        assertEquals(RESUME_ID, snapshot.resumeId());
        assertEquals(3, snapshot.versionNo());
        assertEquals("简历《Java后端开发简历》第 3 版", snapshot.describe());
    }

    @Test
    void shouldRejectNullResumeId() {
        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(null, STUDENT));

        assertEquals(ResultCode.PARAM_INVALID, exception.getResultCode());
        verifyNoInteractions(resumeService);
    }

    @Test
    void shouldRejectMissingResume() {
        when(resumeService.getResume(eq(999999L), any()))
                .thenThrow(new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(999999L, STUDENT));

        assertEquals(ResultCode.NOT_FOUND, exception.getResultCode());
    }

    @Test
    void shouldRejectOthersResume() {
        when(resumeService.getResume(eq(RESUME_ID), any()))
                .thenReturn(detail(RESUME_ID, 100L, "READY", 1));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    void shouldRejectOthersResumeWhenResumeModuleDenies() {
        when(resumeService.getResume(eq(RESUME_ID), any()))
                .thenThrow(new BizException(ResultCode.FORBIDDEN, "无权查看该简历"));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
    }

    @Test
    void shouldRejectDraftResume() {
        when(resumeService.getResume(eq(RESUME_ID), any()))
                .thenReturn(detail(RESUME_ID, STUDENT_ID, "DRAFT", 1));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    @Test
    void shouldRejectResumeWithoutVersion() {
        when(resumeService.getResume(eq(RESUME_ID), any()))
                .thenReturn(detail(RESUME_ID, STUDENT_ID, "READY", null));

        BizException exception = assertThrows(
                BizException.class, () -> resumeReferenceProvider.resolve(RESUME_ID, STUDENT));

        assertEquals(ResultCode.CONFLICT, exception.getResultCode());
    }

    private ResumeDetailView detail(Long resumeId, Long userId, String status, Integer versionNo) {
        return new ResumeDetailView(
                resumeId,
                userId,
                "测试学生",
                "Java后端开发简历",
                "resume.pdf",
                "pdf",
                status,
                "CLASSIC",
                new ResumeContent("CLASSIC", null, List.of(), List.of(), List.of(),
                        List.of("Java", "Spring Boot"), "熟悉后端开发"),
                versionNo,
                null,
                "SUCCESS",
                null,
                LocalDateTime.now(),
                null,
                true,
                null,
                LocalDateTime.now(),
                LocalDateTime.now());
    }
}
