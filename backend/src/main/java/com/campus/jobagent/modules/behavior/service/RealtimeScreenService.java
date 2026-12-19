package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.vo.RealtimeSnapshotView;

public interface RealtimeScreenService {

    /**
     * 生成当前登录辅导员/院系管理员数据范围内的实时大屏快照。
     */
    RealtimeSnapshotView snapshot(Long userId);
}
