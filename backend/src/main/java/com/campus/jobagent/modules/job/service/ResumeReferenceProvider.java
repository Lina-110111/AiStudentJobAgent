package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.enums.ResumeStatus;
import com.campus.jobagent.modules.resume.service.ResumeService;
import com.campus.jobagent.modules.resume.vo.ResumeReferenceView;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 岗位模块内的简历引用适配器。
 *
 * <p>岗位匹配与投递统一调用简历模块的契约方法
 * {@link ResumeService#resolveForCurrentStudent(Long, Long)}，由简历模块负责逻辑删除、归属、
 * {@code READY} 状态与最新版本的校验，岗位模块不查询 {@code resume}/{@code resume_version} 表、
 * 不复制解析器、不读取上传文件。</p>
 *
 * <p>异常语义与《简历契约交接说明》一致：400 未选择简历、401 未登录、404 简历不存在、
 * 403 他人简历、409 简历未就绪或无版本；这里只把提示语调整成岗位场景下的表述。</p>
 */
@Component
public class ResumeReferenceProvider {

    private static final Logger log = LoggerFactory.getLogger(ResumeReferenceProvider.class);

    private final ResumeService resumeService;

    private final ObjectMapper objectMapper;

    public ResumeReferenceProvider(ResumeService resumeService, ObjectMapper objectMapper) {
        this.resumeService = resumeService;
        this.objectMapper = objectMapper;
    }

    /**
     * 校验并读取当前学生可用的简历快照。
     *
     * @param resumeId  前端选择的简历ID，必填
     * @param principal 当前登录用户，用户ID只能来自 JWT
     */
    public ResumeSnapshot resolve(Long resumeId, JwtPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        ResumeReferenceView view;
        try {
            view = resumeService.resolveForCurrentStudent(resumeId, principal.userId());
        } catch (BizException exception) {
            if (exception.getResultCode() == ResultCode.NOT_FOUND) {
                throw new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除");
            }
            if (exception.getResultCode() == ResultCode.FORBIDDEN) {
                throw new BizException(ResultCode.FORBIDDEN, "不能使用他人的简历");
            }
            throw exception;
        }

        if (view == null) {
            throw new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除");
        }
        if (!ResumeStatus.READY.name().equals(view.status())) {
            throw new BizException(ResultCode.CONFLICT, "简历尚未完成解析，请先上传或解析后再使用");
        }
        return new ResumeSnapshot(
                view.resumeId(),
                view.userId(),
                view.title(),
                view.status(),
                view.versionId(),
                view.versionNo(),
                readContent(view.contentJson()));
    }

    /**
     * 把契约返回的结构化 JSON 还原为简历内容对象，解析失败时返回 null，由匹配逻辑回退到学生档案。
     */
    private ResumeContent readContent(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(contentJson, ResumeContent.class);
        } catch (JsonProcessingException exception) {
            log.warn("简历版本内容解析失败，已回退到学生档案：{}", exception.getMessage());
            return null;
        }
    }

    /**
     * 简历快照：投递时把 resumeId 与版本固定下来，学生后续编辑只会新增版本。
     */
    public record ResumeSnapshot(
            Long resumeId,
            Long userId,
            String title,
            String status,
            Long versionId,
            Integer versionNo,
            ResumeContent content
    ) {

        public String describe() {
            String safeTitle = title == null || title.isBlank() ? "未命名简历" : title;
            return "简历《" + safeTitle + "》第 " + versionNo + " 版";
        }
    }
}
