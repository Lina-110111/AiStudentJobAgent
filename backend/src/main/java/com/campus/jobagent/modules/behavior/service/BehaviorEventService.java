package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.dto.BehaviorEventBatchRequest;
import com.campus.jobagent.modules.behavior.vo.BehaviorEventAcceptView;
import com.campus.jobagent.modules.behavior.vo.UserFeatureView;

import java.util.List;

public interface BehaviorEventService {

    /**
     * 采集当前登录用户上报的一批行为事件，并实时更新兴趣特征。
     * userId 必须由控制器从 JWT 解析后传入。
     */
    BehaviorEventAcceptView recordEvents(Long userId, BehaviorEventBatchRequest request);

    /**
     * 供服务端切面等可信链路写入行为（如岗位详情浏览、投递成功）。
     * 任何异常都不应影响主业务，实现内部做降级处理。
     */
    void recordSystemEvent(Long userId, String eventType, String targetType,
                           String targetId, String source);

    /**
     * 搜索接口切面专用：记录搜索词与筛选条件，并实时更新关键词/城市/类型特征。
     */
    void recordSearchEvent(Long userId, String keyword, String city, String jobType);

    /**
     * 查询当前用户的实时兴趣特征。
     */
    List<UserFeatureView> listMyFeatures(Long userId);
}
