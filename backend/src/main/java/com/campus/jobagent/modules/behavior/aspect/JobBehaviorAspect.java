package com.campus.jobagent.modules.behavior.aspect;

import com.campus.jobagent.modules.behavior.service.BehaviorEventService;
import com.campus.jobagent.security.JwtPrincipal;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 岗位核心行为的服务端采集切面。
 * <p>
 * 不修改成员3的 JobController / JobService：在接口成功返回后记录
 * VIEW_JOB（查看岗位详情）与 APPLY_JOB（投递成功）。
 * 用户身份仍只从 SecurityContext 中的 JwtPrincipal 获取，
 * 采集失败由 BehaviorEventService 降级吞掉，不影响岗位主流程。
 */
@Aspect
@Component
public class JobBehaviorAspect {

    private final BehaviorEventService behaviorEventService;

    public JobBehaviorAspect(BehaviorEventService behaviorEventService) {
        this.behaviorEventService = behaviorEventService;
    }

    @AfterReturning(
            "execution(public * com.campus.jobagent.modules.job.controller.JobController.getJob(..))")
    public void afterViewJob(JoinPoint joinPoint) {
        Long jobId = firstLongArg(joinPoint);
        if (jobId == null) {
            return;
        }
        behaviorEventService.recordSystemEvent(
                currentUserId(), "VIEW_JOB", "JOB", String.valueOf(jobId), "SERVER_ASPECT");
    }

    @AfterReturning(
            "execution(public * com.campus.jobagent.modules.job.controller.JobController.applyJob(..))")
    public void afterApplyJob(JoinPoint joinPoint) {
        Long jobId = firstLongArg(joinPoint);
        if (jobId == null) {
            return;
        }
        behaviorEventService.recordSystemEvent(
                currentUserId(), "APPLY_JOB", "JOB", String.valueOf(jobId), "SERVER_ASPECT");
    }

    private Long firstLongArg(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0 || !(args[0] instanceof Long jobId)) {
            return null;
        }
        return jobId;
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof JwtPrincipal principal) {
            return principal.userId();
        }
        return null;
    }
}
