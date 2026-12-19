package com.campus.jobagent.modules.behavior.push;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 大屏推送脏标记：特征计算消费到新事件后置位，
 * 定时推送线程按固定频率合并推送，避免每条事件都全量聚合+推送。
 */
@Component
public class DashboardPushState {

    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public void markDirty() {
        dirty.set(true);
    }

    /**
     * 取出并清除脏标记。getAndSet(false) 与推送期间到达的新事件配合：
     * 推送过程中再次 markDirty 会保留为 true，触发下一周期补推。
     */
    public boolean consumeDirty() {
        return dirty.getAndSet(false);
    }
}
