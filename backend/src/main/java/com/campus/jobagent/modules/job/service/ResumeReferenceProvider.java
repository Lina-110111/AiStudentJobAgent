package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.resume.dto.ResumeContent;
import com.campus.jobagent.modules.resume.enums.ResumeStatus;
import com.campus.jobagent.modules.resume.service.ResumeService;
import com.campus.jobagent.modules.resume.vo.ResumeDetailView;
import com.campus.jobagent.security.JwtPrincipal;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 岗位模块内的简历引用适配器。
 *
 * <p>岗位匹配与投递需要读取“当前学生本人、状态为 READY、带版本号”的简历。
 * 按团队约定，岗位模块不直接查询 resume/resume_version 表，也不复制简历解析器，
 * 统一通过简历模块对外暴露的 {@link ResumeService} 只读接口获取；
 * 校验失败时的 ResultCode 与提示语遵循《简历契约交接说明》的异常语义：
 * 400 未选择简历、401 未登录、404 简历不存在、403 他人简历、409 简历未就绪。</p>
 *
 * <p>说明：交接说明中约定的 {@code resolveForCurrentStudent(Long, Long)} 尚未合入 main，
 * 因此这里先用 {@link ResumeService#getResume(Long, JwtPrincipal)} 完成同样的“校验 + 读取”，
 * 并在岗位模块内补齐归属/状态/版本的判断。待契约合入后，只需替换本类内部实现，
 * 调用方（匹配、投递）无需改动。</p>
 */
@Component
public class ResumeReferenceProvider {

    private final ResumeService resumeService;

    public ResumeReferenceProvider(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    /**
     * 校验并读取当前学生可用的简历快照。
     *
     * @param resumeId  前端选择的简历ID，必填
     * @param principal 当前登录用户，用户ID只能来自 JWT
     */
    public ResumeSnapshot resolve(Long resumeId, JwtPrincipal principal) {
        if (resumeId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "请选择要使用的简历");
        }
        if (principal == null || principal.userId() == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        ResumeDetailView detail;
        try {
            detail = resumeService.getResume(resumeId, principal);
        } catch (BizException exception) {
            if (exception.getResultCode() == ResultCode.NOT_FOUND) {
                throw new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除");
            }
            if (exception.getResultCode() == ResultCode.FORBIDDEN) {
                throw new BizException(ResultCode.FORBIDDEN, "不能使用他人的简历");
            }
            throw exception;
        }

        if (detail == null) {
            throw new BizException(ResultCode.NOT_FOUND, "简历不存在或已删除");
        }
        if (!Objects.equals(detail.userId(), principal.userId())) {
            throw new BizException(ResultCode.FORBIDDEN, "不能使用他人的简历");
        }
        if (!ResumeStatus.READY.name().equals(detail.status())) {
            throw new BizException(ResultCode.CONFLICT, "简历尚未完成解析，请先上传或解析后再使用");
        }
        if (detail.latestVersionNo() == null || detail.latestVersionNo() < 1) {
            throw new BizException(ResultCode.CONFLICT, "简历暂无可用版本，请重新解析后再使用");
        }
        return new ResumeSnapshot(
                detail.id(),
                detail.userId(),
                detail.title(),
                detail.status(),
                detail.latestVersionNo(),
                detail.content());
    }

    /**
     * 简历快照：投递时把 resumeId 与 versionNo 固定下来，学生后续编辑只会新增版本。
     */
    public record ResumeSnapshot(
            Long resumeId,
            Long userId,
            String title,
            String status,
            Integer versionNo,
            ResumeContent content
    ) {

        public String describe() {
            String safeTitle = title == null || title.isBlank() ? "未命名简历" : title;
            return "简历《" + safeTitle + "》第 " + versionNo + " 版";
        }
    }
}
