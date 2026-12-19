package com.campus.jobagent.modules.behavior.aspect;

import com.campus.jobagent.modules.behavior.service.BehaviorEventService;
import com.campus.jobagent.modules.search.dto.JobSearchQuery;
import com.campus.jobagent.security.JwtPrincipal;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 岗位搜索行为采集切面（成员3 的 SearchController 不改一行代码）。
 * 搜索词、城市、岗位类型直接进入实时兴趣特征。
 */
@Aspect
@Component
public class SearchBehaviorAspect {

    private final BehaviorEventService behaviorEventService;

    public SearchBehaviorAspect(BehaviorEventService behaviorEventService) {
        this.behaviorEventService = behaviorEventService;
    }

    @AfterReturning(
            "execution(public * com.campus.jobagent.modules.search.controller.SearchController.searchJobs(..))")
    public void afterSearchJobs(JoinPoint joinPoint) {
        JobSearchQuery query = firstQueryArg(joinPoint);
        if (query == null) {
            return;
        }
        behaviorEventService.recordSearchEvent(
                currentUserId(), query.keyword(), query.city(), query.jobType());
    }

    private JobSearchQuery firstQueryArg(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            if (arg instanceof JobSearchQuery query) {
                return query;
            }
        }
        return null;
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
