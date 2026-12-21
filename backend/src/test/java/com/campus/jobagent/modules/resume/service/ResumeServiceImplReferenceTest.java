package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.entity.Resume;
import com.campus.jobagent.modules.resume.entity.ResumeVersion;
import com.campus.jobagent.modules.resume.enums.ResumeStatus;
import com.campus.jobagent.modules.resume.mapper.ResumeDiagnosisMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeParseRecordMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeVersionMapper;
import com.campus.jobagent.modules.resume.vo.ResumeReferenceView;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 跨模块简历引用契约（简历归属校验 / READY 状态校验 / 版本读取）单元测试。
 */
class ResumeServiceImplReferenceTest {

    private static final long STUDENT_ID = 1L;
    private static final long OTHER_STUDENT_ID = 2L;
    private static final long RESUME_ID = 101L;
    private static final long VERSION_ID = 9001L;

    private ResumeMapper resumeMapper;
    private ResumeVersionMapper versionMapper;
    private ResumeServiceImpl service;

    @BeforeEach
    void setUp() {
        resumeMapper = mock(ResumeMapper.class);
        versionMapper = mock(ResumeVersionMapper.class);
        service = new ResumeServiceImpl(
                resumeMapper,
                versionMapper,
                mock(ResumeParseRecordMapper.class),
                mock(ResumeDiagnosisMapper.class),
                mock(ResumeFileStorage.class),
                mock(ResumeTextExtractor.class),
                mock(ResumeStructureParser.class),
                mock(ResumeDiagnosisEngine.class),
                mock(SysUserMapper.class),
                mock(DataScopeService.class),
                new ObjectMapper(),
                mock(com.campus.jobagent.modules.file.service.FileService.class));
    }

    @Test
    @DisplayName("本人 READY 简历：返回归属、状态与最新版本")
    void returnsReferenceForOwnReadyResume() {
        when(resumeMapper.selectById(RESUME_ID)).thenReturn(resume(STUDENT_ID, ResumeStatus.READY));
        when(versionMapper.selectList(any())).thenReturn(List.of(version()));

        ResumeReferenceView view = service.resolveForCurrentStudent(RESUME_ID, STUDENT_ID);

        assertThat(view.resumeId()).isEqualTo(RESUME_ID);
        assertThat(view.userId()).isEqualTo(STUDENT_ID);
        assertThat(view.status()).isEqualTo("READY");
        assertThat(view.versionId()).isEqualTo(VERSION_ID);
        assertThat(view.versionNo()).isEqualTo(3);
        assertThat(view.contentJson()).contains("Java");
    }

    @Test
    @DisplayName("他人简历：拒绝并返回 FORBIDDEN")
    void rejectsOtherStudentsResume() {
        when(resumeMapper.selectById(RESUME_ID)).thenReturn(resume(OTHER_STUDENT_ID, ResumeStatus.READY));

        assertThatThrownBy(() -> service.resolveForCurrentStudent(RESUME_ID, STUDENT_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.FORBIDDEN);
    }

    @Test
    @DisplayName("DRAFT 简历：拒绝并返回 CONFLICT")
    void rejectsDraftResume() {
        when(resumeMapper.selectById(RESUME_ID)).thenReturn(resume(STUDENT_ID, ResumeStatus.DRAFT));

        assertThatThrownBy(() -> service.resolveForCurrentStudent(RESUME_ID, STUDENT_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.CONFLICT);
    }

    @Test
    @DisplayName("READY 但无版本：拒绝并返回 CONFLICT")
    void rejectsReadyResumeWithoutVersion() {
        when(resumeMapper.selectById(RESUME_ID)).thenReturn(resume(STUDENT_ID, ResumeStatus.READY));
        when(versionMapper.selectList(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.resolveForCurrentStudent(RESUME_ID, STUDENT_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.CONFLICT);
    }

    @Test
    @DisplayName("简历不存在或已逻辑删除：返回 NOT_FOUND")
    void rejectsDeletedResume() {
        when(resumeMapper.selectById(RESUME_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.resolveForCurrentStudent(RESUME_ID, STUDENT_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.NOT_FOUND);
    }

    @Test
    @DisplayName("缺少简历 ID：返回 PARAM_INVALID")
    void rejectsMissingResumeId() {
        assertThatThrownBy(() -> service.resolveForCurrentStudent(null, STUDENT_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.PARAM_INVALID);
    }

    @Test
    @DisplayName("缺少当前用户：返回 UNAUTHORIZED")
    void rejectsMissingCurrentUser() {
        assertThatThrownBy(() -> service.resolveForCurrentStudent(RESUME_ID, null))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getResultCode())
                .isEqualTo(ResultCode.UNAUTHORIZED);
    }

    private Resume resume(long userId, ResumeStatus status) {
        Resume resume = new Resume();
        resume.setId(RESUME_ID);
        resume.setUserId(userId);
        resume.setTitle("Java 后端实习简历");
        resume.setStatus(status);
        return resume;
    }

    private ResumeVersion version() {
        ResumeVersion version = new ResumeVersion();
        version.setId(VERSION_ID);
        version.setResumeId(RESUME_ID);
        version.setVersionNo(3);
        version.setContentJson("{\"basic\":{\"name\":\"黄艺艺\",\"skills\":[\"Java\"]}}");
        return version;
    }
}