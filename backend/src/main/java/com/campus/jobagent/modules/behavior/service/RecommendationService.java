package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.vo.RecommendationResultView;

public interface RecommendationService {

    /**
     * 基于当前登录学生的实时兴趣特征生成岗位推荐，并保存推荐批次快照。
     */
    RecommendationResultView recommendJobs(Long userId, int limit);
}
