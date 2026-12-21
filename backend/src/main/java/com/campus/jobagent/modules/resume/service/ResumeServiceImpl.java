package com.campus.jobagent.modules.resume.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.file.service.FileService;
import com.campus.jobagent.modules.file.vo.FileRecordView;
import com.campus.jobagent.modules.resume.dto.DiagnoseRequest;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.dto.ResumeContentRequest;
import com.campus.jobagent.modules.resume.dto.ResumeQuery;
import com.campus.jobagent.modules.resume.entity.Resume;
import com.campus.jobagent.modules.resume.entity.ResumeDiagnosis;
import com.campus.jobagent.modules.resume.entity.ResumeParseRecord;
import com.campus.jobagent.modules.resume.entity.ResumeVersion;
import com.campus.jobagent.modules.resume.enums.ParseStatus;
import com.campus.jobagent.modules.resume.enums.ResumeStatus;
import com.campus.jobagent.modules.resume.enums.ResumeTemplate;
import com.campus.jobagent.modules.resume.mapper.ResumeDiagnosisMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeParseRecordMapper;
import com.campus.jobagent.modules.resume.mapper.ResumeVersionMapper;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.modules.resume.vo.ResumeDiagnosisView;
import com.campus.jobagent.modules.resume.vo.ResumeListItemView;
import com.campus.jobagent.modules.resume.vo.ResumeReferenceView;
import com.campus.jobagent.modules.resume.vo.ResumeTemplateView;
import com.campus.jobagent.modules.resume.vo.ResumeVersionView;
import com.campus.jobagent.modules.user.entity.SysUser;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 智能简历业务实现。
 * <p>
 * 数据范围：学生只能操作本人简历；辅导员与院系管理员可查看授权范围内学生的简历，
 * 但不能编辑、解析或诊断。
 */
@Service
public class ResumeServiceImpl implements ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeServiceImpl.class);

    private static final int MAX_TITLE_LENGTH = 100;

    private static final int MAX_FILE_NAME_LENGTH = 200;

    private final ResumeMapper resumeMapper;

    private final ResumeVersionMapper versionMapper;

    private final ResumeParseRecordMapper parseRecordMapper;

    private final ResumeDiagnosisMapper diagnosisMapper;

    private final ResumeFileStorage fileStorage;

    private final ResumeTextExtractor textExtractor;

    private final ResumeStructureParser structureParser;

    private final ResumeDiagnosisEngine diagnosisEngine;

    private final SysUserMapper sysUserMapper;

    private final DataScopeService dataScopeService;

    private final ObjectMapper objectMapper;

    /** 文件中心：分片上传后按 fileId 取回已落盘的文件内容。 */
    private final FileService fileService;

    public ResumeServiceImpl(ResumeMapper resumeMapper,
                             ResumeVersionMapper versionMapper,
                             ResumeParseRecordMapper parseRecordMapper,
                             ResumeDiagnosisMapper diagnosisMapper,
                             ResumeFileStorage fileStorage,
                             ResumeTextExtractor textExtractor,
                             ResumeStructureParser structureParser,
                             ResumeDiagnosisEngine diagnosisEngine,
                             SysUserMapper sysUserMapper,
                             DataScopeService dataScopeService,
                             ObjectMapper objectMapper,
                             FileService fileService) {
        this.resumeMapper = resumeMapper;
        this.versionMapper = versionMapper;
        this.parseRecordMapper = parseRecordMapper;
        this.diagnosisMapper = diagnosisMapper;
        this.fileStorage = fileStorage;
        this.textExtractor = textExtractor;
        this.structureParser = structureParser;
        this.diagnosisEngine = diagnosisEngine;
        this.sysUserMapper = sysUserMapper;
        this.dataScopeService = dataScopeService;
        this.objectMapper = objectMapper;
        this.fileService = fileService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ResumeListItemView> pageResumes(ResumeQuery query, JwtPrincipal principal) {
        var wrapper = Wrappers.<Resume>lambdaQuery()
                .orderByDesc(Resume::getCreatedAt)
                .orderByDesc(Resume::getId);

        if (hasRole(principal, RoleCode.STUDENT)) {
            wrapper.eq(Resume::getUserId, principal.userId());
        } else {
            requireRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN);
            if (query.getStudentId() == null) {
                throw new BizException(ResultCode.PARAM_INVALID, "请指定需要查询的学生");
            }
            if (!dataScopeService.canAccessStudent(principal.userId(), query.getStudentId())) {
                throw new BizException(ResultCode.FORBIDDEN, "无权查看该学生的简历");
            }
            wrapper.eq(Resume::getUserId, query.getStudentId());
        }

        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(inner -> inner.like(Resume::getTitle, keyword)
                    .or().like(Resume::getFileName, keyword));
        }

        IPage<Resume> page = resumeMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        List<Resume> records = page.getRecords();
        List<ResumeListItemView> views = buildListViews(records);
        return new PageResult<>(views, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDetailView getResume(Long id, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        if (!canView(resume, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该简历");
        }
        return buildDetail(resume, principal);
    }

    @Override
    @Transactional
    public ResumeDetailView upload(MultipartFile file, String title, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        String relativePath = fileStorage.store(file, principal.userId());
        String originalName = trimFileName(file.getOriginalFilename());

        Resume resume = new Resume();
        resume.setUserId(principal.userId());
        resume.setTitle(resolveTitle(title, originalName));
        resume.setFileName(originalName);
        resume.setFileUrl(relativePath);
        resume.setFileType(fileStorage.detectExtension(originalName));
        resume.setStatus(ResumeStatus.DRAFT);
        resumeMapper.insert(resume);

        String failure = parseAndSave(resume);
        if (failure != null) {
            log.info("简历上传后自动解析失败，resumeId={}, 原因={}", resume.getId(), failure);
        }
        return buildDetail(resume, principal);
    }

    @Override
    @Transactional
    public ResumeDetailView uploadFromStoredFile(Long fileId, String title, JwtPrincipal principal) {
        requireRole(principal, RoleCode.STUDENT);
        if (fileId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "缺少文件 id，请先完成分片上传");
        }
        FileRecordView record = fileService.getRecord(fileId);
        if (record == null) {
            throw new BizException(ResultCode.NOT_FOUND, "文件不存在或已被清理，请重新上传");
        }
        String relativePath = fileStorage.storeFromResource(
                fileService.loadContent(fileId), record.fileName(), principal.userId());
        String originalName = trimFileName(record.fileName());

        Resume resume = new Resume();
        resume.setUserId(principal.userId());
        resume.setTitle(resolveTitle(title, originalName));
        resume.setFileName(originalName);
        resume.setFileUrl(relativePath);
        resume.setFileType(fileStorage.detectExtension(originalName));
        resume.setStatus(ResumeStatus.DRAFT);
        resumeMapper.insert(resume);

        String failure = parseAndSave(resume);
        if (failure != null) {
            log.info("简历上传后自动解析失败，resumeId={}, 原因={}", resume.getId(), failure);
        }
        return buildDetail(resume, principal);
    }

    @Override
    @Transactional
    public ResumeDetailView parse(Long id, JwtPrincipal principal) {
        Resume resume = requireOwnedResume(id, principal);
        String failure = parseAndSave(resume);
        if (failure != null) {
            throw new BizException(ResultCode.PARAM_INVALID, failure);
        }
        return buildDetail(resume, principal);
    }

    @Override
    @Transactional
    public ResumeDetailView update(Long id, ResumeContentRequest request, JwtPrincipal principal) {
        Resume resume = requireOwnedResume(id, principal);
        ResumeContent content = request.toContent();
        String templateCode = StringUtils.hasText(content.templateCode())
                ? ResumeTemplate.parse(content.templateCode()).name()
                : previousTemplateCode(resume.getId());
        ResumeContent normalized = withTemplate(content, templateCode);
        saveVersion(resume.getId(), normalized);
        resume.setTitle(request.title().trim());
        resume.setStatus(ResumeStatus.READY);
        resume.setUpdatedAt(LocalDateTime.now());
        resumeMapper.updateById(resume);
        return buildDetail(resume, principal);
    }

    @Override
    @Transactional
    public void delete(Long id, JwtPrincipal principal) {
        Resume resume = requireOwnedResume(id, principal);
        resumeMapper.deleteById(resume.getId());
    }

    @Override
    @Transactional
    public ResumeDiagnosisView diagnose(Long id, DiagnoseRequest request, JwtPrincipal principal) {
        Resume resume = requireOwnedResume(id, principal);
        ResumeContent content = currentContent(resume.getId());
        ResumeParseRecord lastParse = latestParseRecord(resume.getId());
        String targetPosition = request == null ? null : trimToNull(request.targetPosition());
        if (targetPosition == null && content.basic() != null) {
            targetPosition = trimToNull(content.basic().jobIntention());
        }
        String rawText = lastParse == null ? null : lastParse.getRawText();
        ResumeDiagnosisEngine.Outcome outcome = diagnosisEngine.diagnose(content, rawText, targetPosition);

        ResumeDiagnosis entity = new ResumeDiagnosis();
        entity.setResumeId(resume.getId());
        entity.setUserId(principal.userId());
        entity.setTargetPosition(targetPosition);
        entity.setScore(outcome.score());
        entity.setReportJson(writeJson(outcome.report()));
        entity.setSourceType(outcome.sourceType());
        entity.setModelName(outcome.modelName());
        diagnosisMapper.insert(entity);
        return toDiagnosisView(entity, outcome.report());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDiagnosisView getLatestDiagnosis(Long id, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        if (!canView(resume, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该简历的诊断报告");
        }
        ResumeDiagnosis diagnosis = latestDiagnosisEntity(resume.getId());
        if (diagnosis == null) {
            throw new BizException(ResultCode.NOT_FOUND, "该简历还没有诊断报告，请先执行 AI 诊断");
        }
        return toDiagnosisView(diagnosis, readReport(diagnosis.getReportJson()));
    }

    @Override
    public List<ResumeTemplateView> listTemplates() {
        return Arrays.stream(ResumeTemplate.values())
                .map(template -> new ResumeTemplateView(
                        template.name(),
                        template.getTemplateName(),
                        template.getDescription(),
                        template.getSuitableFor(),
                        template.getAccentColor()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeVersionView> listVersions(Long id, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        if (!canView(resume, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该简历的历史版本");
        }
        return versionMapper.selectList(Wrappers.<ResumeVersion>lambdaQuery()
                        .eq(ResumeVersion::getResumeId, resume.getId())
                        .orderByDesc(ResumeVersion::getVersionNo))
                .stream()
                .map(version -> new ResumeVersionView(
                        version.getVersionNo(),
                        templateOf(version.getContentJson()),
                        version.getCreatedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeContent getVersionContent(Long id, Integer versionNo, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        if (!canView(resume, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该简历的历史版本");
        }
        List<ResumeVersion> versions = versionMapper.selectList(Wrappers.<ResumeVersion>lambdaQuery()
                .eq(ResumeVersion::getResumeId, resume.getId())
                .eq(ResumeVersion::getVersionNo, versionNo)
                .last("LIMIT 1"));
        if (versions.isEmpty()) {
            throw new BizException(ResultCode.NOT_FOUND, "简历版本不存在");
        }
        return readContent(versions.get(0).getContentJson());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeFile download(Long id, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        if (!canView(resume, principal)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权下载该简历原文件");
        }
        return new ResumeFile(fileStorage.load(resume.getFileUrl()), resume.getFileName(),
                resume.getFileType());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeReferenceView resolveForCurrentStudent(Long resumeId, Long currentUserId) {
        if (resumeId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "请选择要使用的简历");
        }
        if (currentUserId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "未获取到当前登录学生身份");
        }
        Resume resume = requireResume(resumeId);
        if (!currentUserId.equals(resume.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权使用他人的简历");
        }
        if (resume.getStatus() != ResumeStatus.READY) {
            throw new BizException(ResultCode.CONFLICT, "该简历尚未完成解析，请先在简历模块完成解析或在线编辑后再使用");
        }
        ResumeVersion version = latestVersion(resume.getId());
        if (version == null) {
            throw new BizException(ResultCode.CONFLICT, "该简历还没有可用版本，请先完成解析或在线编辑");
        }
        return new ResumeReferenceView(
                resume.getId(),
                resume.getUserId(),
                resume.getTitle(),
                resume.getStatus().name(),
                version.getId(),
                version.getVersionNo(),
                version.getContentJson());
    }

    /**
     * 提取原文、结构化解析并保存新版本，返回 null 表示成功，否则返回失败原因。
     */
    private String parseAndSave(Resume resume) {
        ResumeParseRecord record = new ResumeParseRecord();
        record.setResumeId(resume.getId());
        record.setParseStatus(ParseStatus.PROCESSING);
        record.setParserName(ResumeStructureParser.PARSER_NAME);
        parseRecordMapper.insert(record);

        try {
            Path path = fileStorage.loadPath(resume.getFileUrl());
            String rawText = textExtractor.extract(path, resume.getFileType());
            ResumeContent parsed = structureParser.parse(rawText);
            ResumeContent content = withTemplate(parsed, previousTemplateCode(resume.getId()));
            String json = writeJson(content);

            saveVersion(resume.getId(), content);
            record.setRawText(rawText);
            record.setParsedJson(json);
            record.setParseStatus(ParseStatus.SUCCESS);
            record.setErrorMessage(null);
            parseRecordMapper.updateById(record);

            resume.setStatus(ResumeStatus.READY);
            resume.setUpdatedAt(LocalDateTime.now());
            resumeMapper.updateById(resume);
            return null;
        } catch (BizException exception) {
            markParseFailed(record, exception.getMessage());
            return exception.getMessage();
        } catch (Exception exception) {
            log.error("简历解析异常, resumeId={}", resume.getId(), exception);
            markParseFailed(record, "简历解析失败，请稍后重试或联系管理员");
            return "简历解析失败，请稍后重试或联系管理员";
        }
    }

    private void markParseFailed(ResumeParseRecord record, String message) {
        record.setParseStatus(ParseStatus.FAILED);
        record.setErrorMessage(message != null && message.length() > 500
                ? message.substring(0, 500) : message);
        parseRecordMapper.updateById(record);
    }

    private void saveVersion(Long resumeId, ResumeContent content) {
        ResumeVersion version = new ResumeVersion();
        version.setResumeId(resumeId);
        version.setVersionNo(nextVersionNo(resumeId));
        version.setContentJson(writeJson(content));
        versionMapper.insert(version);
    }

    private List<ResumeListItemView> buildListViews(List<Resume> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        List<Long> resumeIds = records.stream().map(Resume::getId).toList();
        Map<Long, ResumeVersion> latestVersions = new HashMap<>();
        versionMapper.selectList(Wrappers.<ResumeVersion>lambdaQuery()
                        .in(ResumeVersion::getResumeId, resumeIds)
                        .orderByDesc(ResumeVersion::getVersionNo))
                .forEach(version -> latestVersions.putIfAbsent(version.getResumeId(), version));

        Map<Long, ResumeParseRecord> latestParses = new HashMap<>();
        parseRecordMapper.selectList(Wrappers.<ResumeParseRecord>lambdaQuery()
                        .in(ResumeParseRecord::getResumeId, resumeIds)
                        .orderByDesc(ResumeParseRecord::getId))
                .forEach(parse -> latestParses.putIfAbsent(parse.getResumeId(), parse));

        Map<Long, ResumeDiagnosis> latestDiagnoses = new HashMap<>();
        diagnosisMapper.selectList(Wrappers.<ResumeDiagnosis>lambdaQuery()
                        .in(ResumeDiagnosis::getResumeId, resumeIds)
                        .orderByDesc(ResumeDiagnosis::getId))
                .forEach(diagnosis -> latestDiagnoses.putIfAbsent(diagnosis.getResumeId(), diagnosis));

        List<Long> userIds = records.stream().map(Resume::getUserId).distinct().toList();
        Map<Long, String> userNames = sysUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, user -> user.getRealName() == null
                        ? user.getUsername() : user.getRealName(), (first, second) -> first));

        List<ResumeListItemView> views = new ArrayList<>();
        for (Resume resume : records) {
            ResumeVersion version = latestVersions.get(resume.getId());
            ResumeParseRecord parse = latestParses.get(resume.getId());
            ResumeDiagnosis diagnosis = latestDiagnoses.get(resume.getId());
            views.add(new ResumeListItemView(
                    resume.getId(),
                    resume.getUserId(),
                    userNames.get(resume.getUserId()),
                    resume.getTitle(),
                    resume.getFileName(),
                    resume.getFileType(),
                    resume.getStatus() == null ? null : resume.getStatus().name(),
                    version == null ? ResumeTemplate.CLASSIC.name() : templateOf(version.getContentJson()),
                    parse == null ? null : nameOf(parse.getParseStatus()),
                    parse == null ? null : parse.getErrorMessage(),
                    diagnosis == null ? null : diagnosis.getScore(),
                    version == null ? null : version.getVersionNo(),
                    resume.getCreatedAt(),
                    resume.getUpdatedAt()));
        }
        return views;
    }

    private ResumeDetailView buildDetail(Resume resume, JwtPrincipal principal) {
        ResumeVersion latestVersion = latestVersion(resume.getId());
        ResumeContent content = latestVersion == null
                ? ResumeContent.empty(ResumeTemplate.CLASSIC.name())
                : readContent(latestVersion.getContentJson());
        ResumeParseRecord lastParse = latestParseRecord(resume.getId());
        ResumeDiagnosis lastDiagnosis = latestDiagnosisEntity(resume.getId());
        SysUser owner = sysUserMapper.selectById(resume.getUserId());
        String studentName = owner == null ? null
                : (owner.getRealName() == null ? owner.getUsername() : owner.getRealName());
        boolean canEdit = hasRole(principal, RoleCode.STUDENT) && resume.getUserId().equals(principal.userId());
        return new ResumeDetailView(
                resume.getId(),
                resume.getUserId(),
                studentName,
                resume.getTitle(),
                resume.getFileName(),
                resume.getFileType(),
                resume.getStatus() == null ? null : resume.getStatus().name(),
                content.templateCode() == null ? ResumeTemplate.CLASSIC.name() : content.templateCode(),
                content,
                latestVersion == null ? null : latestVersion.getVersionNo(),
                lastParse == null ? null : lastParse.getRawText(),
                lastParse == null ? null : nameOf(lastParse.getParseStatus()),
                lastParse == null ? null : lastParse.getErrorMessage(),
                lastParse == null ? null : lastParse.getCreatedAt(),
                lastDiagnosis == null ? null
                        : toDiagnosisView(lastDiagnosis, readReport(lastDiagnosis.getReportJson())),
                canEdit,
                resume.getFileUrl() == null ? null : "/api/v1/resumes/" + resume.getId() + "/file",
                resume.getCreatedAt(),
                resume.getUpdatedAt());
    }

    private ResumeDiagnosisView toDiagnosisView(ResumeDiagnosis diagnosis, DiagnosisReport report) {
        DiagnosisReport safeReport = report == null
                ? new DiagnosisReport(List.of(), List.of(), List.of(), null, List.of(), null)
                : report;
        List<ResumeDiagnosisView.DimensionView> dimensions = safeReport.dimensions().stream()
                .map(dimension -> new ResumeDiagnosisView.DimensionView(
                        dimension.name(), dimension.score(), dimension.comment()))
                .toList();
        return new ResumeDiagnosisView(
                diagnosis.getId(),
                diagnosis.getResumeId(),
                diagnosis.getTargetPosition(),
                diagnosis.getScore(),
                safeReport.advantages(),
                safeReport.weaknesses(),
                safeReport.suggestions(),
                safeReport.summary(),
                dimensions,
                diagnosis.getSourceType() == null ? null : diagnosis.getSourceType().name(),
                diagnosis.getModelName(),
                diagnosis.getCreatedAt(),
                safeReport.disclaimer());
    }

    private Resume requireResume(Long id) {
        Resume resume = resumeMapper.selectById(id);
        if (resume == null) {
            throw new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除");
        }
        return resume;
    }

    private Resume requireOwnedResume(Long id, JwtPrincipal principal) {
        Resume resume = requireResume(id);
        requireRole(principal, RoleCode.STUDENT);
        if (!resume.getUserId().equals(principal.userId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作他人的简历");
        }
        return resume;
    }

    private boolean canView(Resume resume, JwtPrincipal principal) {
        if (resume.getUserId().equals(principal.userId())) {
            return true;
        }
        if (hasRole(principal, RoleCode.COUNSELOR, RoleCode.COLLEGE_ADMIN)) {
            return dataScopeService.canAccessStudent(principal.userId(), resume.getUserId());
        }
        return false;
    }

    private ResumeContent currentContent(Long resumeId) {
        ResumeVersion version = latestVersion(resumeId);
        if (version == null) {
            return ResumeContent.empty(ResumeTemplate.CLASSIC.name());
        }
        return readContent(version.getContentJson());
    }

    private ResumeVersion latestVersion(Long resumeId) {
        List<ResumeVersion> versions = versionMapper.selectList(Wrappers.<ResumeVersion>lambdaQuery()
                .eq(ResumeVersion::getResumeId, resumeId)
                .orderByDesc(ResumeVersion::getVersionNo)
                .last("LIMIT 1"));
        return versions.isEmpty() ? null : versions.get(0);
    }

    private ResumeParseRecord latestParseRecord(Long resumeId) {
        List<ResumeParseRecord> records = parseRecordMapper.selectList(
                Wrappers.<ResumeParseRecord>lambdaQuery()
                        .eq(ResumeParseRecord::getResumeId, resumeId)
                        .orderByDesc(ResumeParseRecord::getId)
                        .last("LIMIT 1"));
        return records.isEmpty() ? null : records.get(0);
    }

    private ResumeDiagnosis latestDiagnosisEntity(Long resumeId) {
        List<ResumeDiagnosis> records = diagnosisMapper.selectList(
                Wrappers.<ResumeDiagnosis>lambdaQuery()
                        .eq(ResumeDiagnosis::getResumeId, resumeId)
                        .orderByDesc(ResumeDiagnosis::getId)
                        .last("LIMIT 1"));
        return records.isEmpty() ? null : records.get(0);
    }

    private int nextVersionNo(Long resumeId) {
        ResumeVersion latest = latestVersion(resumeId);
        return latest == null || latest.getVersionNo() == null ? 1 : latest.getVersionNo() + 1;
    }

    private String previousTemplateCode(Long resumeId) {
        ResumeVersion latest = latestVersion(resumeId);
        if (latest == null) {
            return ResumeTemplate.CLASSIC.name();
        }
        return templateOf(latest.getContentJson());
    }

    private ResumeContent withTemplate(ResumeContent content, String templateCode) {
        return new ResumeContent(
                templateCode,
                content.basic(),
                content.education(),
                content.experience(),
                content.project(),
                content.skills(),
                content.selfEvaluation());
    }

    private ResumeContent readContent(String contentJson) {
        if (!StringUtils.hasText(contentJson)) {
            return ResumeContent.empty(ResumeTemplate.CLASSIC.name());
        }
        try {
            ResumeContent content = objectMapper.readValue(contentJson, ResumeContent.class);
            return content == null ? ResumeContent.empty(ResumeTemplate.CLASSIC.name()) : content;
        } catch (Exception exception) {
            log.warn("简历内容 JSON 解析失败: {}", exception.getMessage());
            return ResumeContent.empty(ResumeTemplate.CLASSIC.name());
        }
    }

    private DiagnosisReport readReport(String reportJson) {
        if (!StringUtils.hasText(reportJson)) {
            return null;
        }
        try {
            return objectMapper.readValue(reportJson, DiagnosisReport.class);
        } catch (Exception exception) {
            log.warn("诊断报告 JSON 解析失败: {}", exception.getMessage());
            return null;
        }
    }

    private String templateOf(String contentJson) {
        ResumeContent content = readContent(contentJson);
        String templateCode = content.templateCode();
        return StringUtils.hasText(templateCode) ? templateCode : ResumeTemplate.CLASSIC.name();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "简历内容序列化失败");
        }
    }

    private String resolveTitle(String title, String originalName) {
        String value = trimToNull(title);
        if (value == null) {
            int index = originalName.lastIndexOf('.');
            value = index > 0 ? originalName.substring(0, index) : originalName;
            value = value.replace('_', ' ').trim();
        }
        if (value.isBlank()) {
            value = "我的简历";
        }
        return value.length() > MAX_TITLE_LENGTH ? value.substring(0, MAX_TITLE_LENGTH) : value;
    }

    private String trimFileName(String originalName) {
        String value = originalName == null ? "resume" : originalName.trim();
        if (value.length() > MAX_FILE_NAME_LENGTH) {
            value = value.substring(value.length() - MAX_FILE_NAME_LENGTH);
        }
        return value;
    }

    private String nameOf(ParseStatus status) {
        return status == null ? null : status.name();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private boolean hasRole(JwtPrincipal principal, RoleCode... roles) {
        if (principal == null || principal.roleCodes() == null) {
            return false;
        }
        for (RoleCode role : roles) {
            if (principal.roleCodes().contains(role.name())) {
                return true;
            }
        }
        return false;
    }

    private void requireRole(JwtPrincipal principal, RoleCode... roles) {
        if (!hasRole(principal, roles)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权执行该操作");
        }
    }
}