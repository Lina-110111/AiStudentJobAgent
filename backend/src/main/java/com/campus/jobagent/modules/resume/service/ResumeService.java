package com.campus.jobagent.modules.resume.service;

import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.resume.dto.DiagnoseRequest;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.dto.ResumeContentRequest;
import com.campus.jobagent.modules.resume.dto.ResumeQuery;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.modules.resume.vo.ResumeDiagnosisView;
import com.campus.jobagent.modules.resume.vo.ResumeListItemView;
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

    ResumeDetailView parse(Long id, JwtPrincipal principal);

    ResumeDetailView update(Long id, ResumeContentRequest request, JwtPrincipal principal);

    void delete(Long id, JwtPrincipal principal);

    ResumeDiagnosisView diagnose(Long id, DiagnoseRequest request, JwtPrincipal principal);

    ResumeDiagnosisView getLatestDiagnosis(Long id, JwtPrincipal principal);

    List<ResumeTemplateView> listTemplates();

    List<ResumeVersionView> listVersions(Long id, JwtPrincipal principal);

    ResumeContent getVersionContent(Long id, Integer versionNo, JwtPrincipal principal);

    ResumeFile download(Long id, JwtPrincipal principal);
}