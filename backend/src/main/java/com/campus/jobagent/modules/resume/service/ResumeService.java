package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.resume.dto.DiagnoseRequest;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.dto.ResumeContentRequest;
import com.campus.jobagent.modules.resume.dto.ResumeQuery;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.modules.resume.vo.ResumeDiagnosisView;
import com.campus.jobagent.modules.resume.vo.ResumeListItemView;
import com.campus.jobagent.modules.resume.vo.ResumeReferenceView;
import com.campus.jobagent.modules.resume.vo.ResumeTemplateView;
import com.campus.jobagent.modules.resume.vo.ResumeVersionView;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 智能简历模块服务：上传、解析、诊断、在线编辑与版本管理。
 */
public interface ResumeService {

    PageResult<ResumeListItemView> pageResumes(ResumeQuery query, JwtPrincipal principal);

    ResumeDetailView getResume(Long id, JwtPrincipal principal);

    ResumeDetailView upload(MultipartFile file, String title, JwtPrincipal principal);

    /**
     * 用文件中心已落盘的文件创建简历（配合分片上传）。
     *
     * <p>前端先走 {@code /api/v1/files/chunk/*} 分片上传拿到 {@code fileId}，再调本方法入库，
     * 避免把同一份文件从浏览器上传两次；扩展名、大小、文件头魔数校验与直接上传完全一致。
     *
     * @param fileId 文件中心返回的文件 id
     * @param title  简历标题，空则用原文件名
     */
    ResumeDetailView uploadFromStoredFile(Long fileId, String title, JwtPrincipal principal);

    ResumeDetailView parse(Long id, JwtPrincipal principal);

    ResumeDetailView update(Long id, ResumeContentRequest request, JwtPrincipal principal);

    void delete(Long id, JwtPrincipal principal);

    ResumeDiagnosisView diagnose(Long id, DiagnoseRequest request, JwtPrincipal principal);

    ResumeDiagnosisView getLatestDiagnosis(Long id, JwtPrincipal principal);

    List<ResumeTemplateView> listTemplates();

    List<ResumeVersionView> listVersions(Long id, JwtPrincipal principal);

    ResumeContent getVersionContent(Long id, Integer versionNo, JwtPrincipal principal);

    ResumeFile download(Long id, JwtPrincipal principal);

    /**
     * 跨模块契约：按当前学生校验简历归属与状态，并读取最新可用版本。
     *
     * <p>供岗位匹配、岗位投递等模块调用，调用方只保存 {@code resumeId + versionId} 引用。
     * 校验顺序：简历存在且未逻辑删除 → {@code resume.user_id == currentUserId} →
     * 状态为 {@code READY} → 存在最新 {@code resume_version}。</p>
     *
     * @param resumeId      简历 ID，为空时按参数错误拒绝
     * @param currentUserId 当前登录学生 ID，只能由调用方从 JWT 取得，不接受前端传入
     * @return 简历引用视图，含归属、状态、最新版本号/版本 ID 与内容 JSON
     */
    ResumeReferenceView resolveForCurrentStudent(Long resumeId, Long currentUserId);
}