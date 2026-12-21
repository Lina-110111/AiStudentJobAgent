package com.campus.jobagent.modules.resume.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.audit.OperationLog;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.resume.dto.DiagnoseRequest;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.dto.ResumeContentRequest;
import com.campus.jobagent.modules.resume.dto.ResumeQuery;
import com.campus.jobagent.modules.resume.service.ResumeFile;
import com.campus.jobagent.modules.resume.service.ResumeService;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.modules.resume.vo.ResumeDiagnosisView;
import com.campus.jobagent.modules.resume.vo.ResumeListItemView;
import com.campus.jobagent.modules.resume.vo.ResumeTemplateView;
import com.campus.jobagent.modules.resume.vo.ResumeVersionView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 智能简历模块接口，统一前缀 /api/v1/resumes。
 */
@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping("/upload")
    @PreAuthorize("hasAuthority('api.resume.upload')")
    @OperationLog(module = "resume", action = "UPLOAD_RESUME", targetType = "resume",
            description = "上传简历文件")
    public Result<ResumeDetailView> upload(@RequestParam("file") MultipartFile file,
                                           @RequestParam(value = "title", required = false) String title,
                                           @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("简历上传成功", resumeService.upload(file, title, principal));
    }

    /**
     * 分片上传完成后，用文件中心的 fileId 创建简历（成员2：文件安全与日志 接入点）。
     *
     * <p>前端先把文件切块传到 {@code /api/v1/files/chunk/*}（支持秒传、断点续传），
     * 拿到 fileId 再调本接口入库，浏览器只上传一次字节。
     */
    @PostMapping("/upload-by-file")
    @PreAuthorize("hasAuthority('api.resume.upload')")
    @OperationLog(module = "resume", action = "UPLOAD_RESUME_FROM_FILE", targetType = "resume",
            description = "分片上传后按文件 id 创建简历")
    public Result<ResumeDetailView> uploadByFile(@RequestParam("fileId") Long fileId,
                                                 @RequestParam(value = "title", required = false) String title,
                                                 @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("简历上传成功", resumeService.uploadFromStoredFile(fileId, title, principal));
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('api.resume.page')")
    public Result<PageResult<ResumeListItemView>> page(@ModelAttribute ResumeQuery query,
                                                       @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(resumeService.pageResumes(query, principal));
    }

    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('api.resume.templates')")
    public Result<List<ResumeTemplateView>> templates() {
        return Result.ok(resumeService.listTemplates());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('api.resume.detail')")
    public Result<ResumeDetailView> detail(@PathVariable Long id,
                                           @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(resumeService.getResume(id, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('api.resume.update')")
    @OperationLog(module = "resume", action = "UPDATE_RESUME", targetType = "resume",
            description = "编辑简历内容并生成新版本", recordArgs = false)
    public Result<ResumeDetailView> update(@PathVariable Long id,
                                           @Valid @RequestBody ResumeContentRequest request,
                                           @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("简历已保存为新版本", resumeService.update(id, request, principal));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('api.resume.delete')")
    @OperationLog(module = "resume", action = "DELETE_RESUME", targetType = "resume",
            description = "删除简历")
    public Result<Void> delete(@PathVariable Long id,
                               @AuthenticationPrincipal JwtPrincipal principal) {
        resumeService.delete(id, principal);
        return Result.ok("简历已删除", null);
    }

    @PostMapping("/{id}/parse")
    @PreAuthorize("hasAuthority('api.resume.parse')")
    public Result<ResumeDetailView> parse(@PathVariable Long id,
                                          @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("简历解析完成", resumeService.parse(id, principal));
    }

    @PostMapping("/{id}/diagnose")
    @PreAuthorize("hasAuthority('api.resume.diagnose')")
    @OperationLog(module = "resume", action = "DIAGNOSE_RESUME", targetType = "resume",
            description = "发起简历 AI 诊断")
    public Result<ResumeDiagnosisView> diagnose(@PathVariable Long id,
                                                @RequestBody(required = false) DiagnoseRequest request,
                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok("简历诊断完成", resumeService.diagnose(id, request, principal));
    }

    @GetMapping("/{id}/report")
    @PreAuthorize("hasAuthority('api.resume.report')")
    public Result<ResumeDiagnosisView> report(@PathVariable Long id,
                                              @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(resumeService.getLatestDiagnosis(id, principal));
    }

    @GetMapping("/{id}/versions")
    @PreAuthorize("hasAuthority('api.resume.version.page')")
    public Result<List<ResumeVersionView>> versions(@PathVariable Long id,
                                                    @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(resumeService.listVersions(id, principal));
    }

    @GetMapping("/{id}/versions/{versionNo}")
    @PreAuthorize("hasAuthority('api.resume.version.detail')")
    public Result<ResumeContent> versionContent(@PathVariable Long id,
                                                @PathVariable Integer versionNo,
                                                @AuthenticationPrincipal JwtPrincipal principal) {
        return Result.ok(resumeService.getVersionContent(id, versionNo, principal));
    }

    @GetMapping("/{id}/file")
    @PreAuthorize("hasAuthority('api.resume.file')")
    public ResponseEntity<Resource> file(@PathVariable Long id,
                                         @AuthenticationPrincipal JwtPrincipal principal) {
        ResumeFile file = resumeService.download(id, principal);
        String encodedName = URLEncoder.encode(file.fileName() == null ? "resume" : file.fileName(),
                        StandardCharsets.UTF_8)
                .replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + encodedName + "\"; filename*=UTF-8''" + encodedName)
                .contentType(mediaTypeOf(file.fileType()))
                .body(file.resource());
    }

    private MediaType mediaTypeOf(String fileType) {
        if (fileType == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        return switch (fileType.toUpperCase()) {
            case "PDF" -> MediaType.APPLICATION_PDF;
            case "DOC" -> MediaType.parseMediaType("application/msword");
            case "DOCX" -> MediaType
                    .parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            case "TXT" -> new MediaType("text", "plain", StandardCharsets.UTF_8);
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}