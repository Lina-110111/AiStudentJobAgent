package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.enums.BehaviorEventType;
import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventMessage;
import com.campus.jobagent.modules.behavior.push.DashboardPushState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 行为事件 → 实时兴趣特征的计算处理器。
 * <p>
 * Kafka 消费者与 Kafka 不可用时的本地降级链路都调用本类；
 * {@code behavior_consume_log} 以 event_id 为主键做全局幂等，
 * 保证至少一次投递/降级重试不会重复累加特征权重。
 */
@Service
public class BehaviorFeatureProcessor {

    private static final Logger log = LoggerFactory.getLogger(BehaviorFeatureProcessor.class);

    private static final String TARGET_JOB = "JOB";

    private final BehaviorEventMapper eventMapper;
    private final DashboardPushState pushState;

    public BehaviorFeatureProcessor(BehaviorEventMapper eventMapper,
                                    DashboardPushState pushState) {
        this.eventMapper = eventMapper;
        this.pushState = pushState;
    }

    /**
     * @return true 表示本次首次处理；false 表示重复事件被幂等忽略。
     */
    @Transactional
    public boolean process(BehaviorEventMessage message, String consumerName) {
        if (message == null || message.eventId() == null || message.userId() == null) {
            return false;
        }

        int inserted = eventMapper.insertConsumeLog(message.eventId(), consumerName);
        if (inserted == 0) {
            log.debug("重复行为事件已忽略: eventId={}, consumer={}",
                    message.eventId(), consumerName);
            return false;
        }

        double weight = BehaviorEventType.weightOf(message.eventType());
        String targetType = message.targetType() == null
                ? defaultTargetType(message.eventType())
                : message.targetType().trim().toUpperCase();

        if (TARGET_JOB.equals(targetType) && notBlank(message.targetId())) {
            BehaviorEventMapper.JobMetaRow jobMeta = loadJobMeta(message.targetId());
            String jobType = firstNonBlank(message.jobType(),
                    jobMeta == null ? null : jobMeta.getJobType());
            String city = firstNonBlank(message.city(),
                    jobMeta == null ? null : jobMeta.getCity());

            if (notBlank(jobType)) {
                eventMapper.upsertFeature(message.userId(), "JOB_TYPE",
                        trimTo(jobType, 150), weight);
            }
            if (notBlank(city)) {
                eventMapper.upsertFeature(message.userId(), "CITY",
                        trimTo(city, 150), weight);
            }
        }

        if (BehaviorEventType.SEARCH_JOB.equals(message.eventType())
                && notBlank(message.keyword())) {
            eventMapper.upsertFeature(message.userId(), "KEYWORD",
                    trimTo(message.keyword().trim(), 150), weight);
        }

        // 事务提交后再置脏标记，避免推送线程在特征提交前读到旧数据。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    pushState.markDirty();
                }
            });
        } else {
            pushState.markDirty();
        }
        return true;
    }

    private BehaviorEventMapper.JobMetaRow loadJobMeta(String targetId) {
        try {
            return eventMapper.selectJobMeta(Long.parseLong(targetId.trim()));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String defaultTargetType(String eventType) {
        return switch (eventType) {
            case BehaviorEventType.VIEW_JOB,
                 BehaviorEventType.CLICK_JOB,
                 BehaviorEventType.APPLY_JOB -> TARGET_JOB;
            case BehaviorEventType.VIEW_POLICY -> "POLICY";
            case BehaviorEventType.VIEW_DASHBOARD -> "DASHBOARD";
            default -> "PAGE";
        };
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String firstNonBlank(String first, String second) {
        if (notBlank(first)) {
            return first.trim();
        }
        return notBlank(second) ? second.trim() : null;
    }

    private static String trimTo(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
