package com.campus.jobagent.modules.behavior.messaging;

import com.campus.jobagent.modules.behavior.push.DashboardPushState;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * 大屏推送脏标记的“每实例广播”消费者。
 * <p>
 * 特征计算使用共享消费组 {@code behavior-feature-group}（分区在实例间负载均衡），
 * 只有负责该分区的实例会完成计算。为了让持有 WebSocket 会话的其他实例也能及时
 * 调度本实例的推送，这里复用同一 topic，但每个实例使用独立消费组
 * {@code behavior-dashboard-push-${app.instance-id}}，从而每个实例都能收到全量事件
 * 并置位本地脏标记。与通知模块 notification-broadcast-* 的实例级广播组模式一致。
 * <p>
 * 本消费者不做幂等落库：脏标记只是“尽快聚合一次快照”的信号，重复消费最多触发一次查询。
 */
@Component
public class DashboardDirtyKafkaConsumer {

    private final DashboardPushState pushState;

    public DashboardDirtyKafkaConsumer(DashboardPushState pushState) {
        this.pushState = pushState;
    }

    @KafkaListener(
            topics = "${app.behavior.kafka.topic:jobagent.behavior-event}",
            groupId = "${app.behavior.kafka.push-group-prefix:behavior-dashboard-push-}${app.instance-id:local}",
            autoStartup = "${app.behavior.kafka.listener-enabled:true}")
    public void onBroadcastMessage(String payload, Acknowledgment acknowledgment) {
        pushState.markDirty();
        acknowledgment.acknowledge();
    }
}
