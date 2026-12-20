package com.campus.jobagent.modules.behavior.service;

import com.campus.jobagent.modules.behavior.dto.BehaviorEventBatchRequest;
import com.campus.jobagent.modules.behavior.dto.BehaviorEventRequest;
import com.campus.jobagent.modules.behavior.enums.BehaviorEventType;
import com.campus.jobagent.modules.behavior.mapper.BehaviorEventMapper;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventMessage;
import com.campus.jobagent.modules.behavior.messaging.BehaviorEventPublisher;
import com.campus.jobagent.modules.behavior.vo.BehaviorEventAcceptView;
import com.campus.jobagent.modules.behavior.vo.UserFeatureView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class BehaviorEventServiceImpl implements BehaviorEventService {

    private static final String TARGET_JOB = "JOB";

    private final BehaviorEventMapper eventMapper;
    private final BehaviorEventPublisher eventPublisher;

    public BehaviorEventServiceImpl(BehaviorEventMapper eventMapper,
                                    BehaviorEventPublisher eventPublisher) {
        this.eventMapper = eventMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public BehaviorEventAcceptView recordEvents(Long userId, BehaviorEventBatchRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        List<BehaviorEventRequest> events = request.getEvents();
        List<BehaviorEventMessage> messagesToPublish = new ArrayList<>();
        int accepted = 0;
        int duplicated = 0;
        for (BehaviorEventRequest item : events) {
            String eventType = BehaviorEventType.normalize(item.getEventType());
            String targetType = resolveTargetType(eventType, item.getTargetType());
            String eventId = normalizeEventId(item.getEventId());
            int affected = eventMapper.insertIgnore(
                    eventId,
                    userId,
                    eventType,
                    trimTo(targetType, 30),
                    trimTo(item.getTargetId(), 64),
                    trimTo(item.getKeyword(), 200),
                    trimTo(item.getCity(), 50),
                    trimTo(item.getJobType(), 50),
                    trimTo(item.getSource(), 40),
                    trimTo(item.getSessionId(), 64),
                    trimTo(item.getMetadata(), 1000));
            if (affected > 0) {
                accepted++;
                // 仅收集消息；待数据库事务提交后再投递 Kafka，避免回滚后特征已被消费。
                messagesToPublish.add(new BehaviorEventMessage(
                        eventId,
                        userId,
                        eventType,
                        trimTo(targetType, 30),
                        trimTo(item.getTargetId(), 64),
                        trimTo(item.getKeyword(), 200),
                        trimTo(item.getCity(), 50),
                        trimTo(item.getJobType(), 50),
                        trimTo(item.getSource(), 40)));
            } else {
                duplicated++;
            }
        }
        publishAfterCommit(messagesToPublish);
        return new BehaviorEventAcceptView(events.size(), accepted, duplicated);
    }

    @Override
    public void recordSystemEvent(Long userId, String eventType, String targetType,
                                  String targetId, String source) {
        // 服务端切面采集属于旁路能力，任何失败都不能影响岗位主业务。
        if (userId == null) {
            return;
        }
        try {
            String normalizedType = BehaviorEventType.normalize(eventType);
            String resolvedTargetType = resolveTargetType(normalizedType, targetType);
            String eventId = UUID.randomUUID().toString().replace("-", "");
            int affected = eventMapper.insertIgnore(
                    eventId,
                    userId,
                    normalizedType,
                    trimTo(resolvedTargetType, 30),
                    trimTo(targetId, 64),
                    null, null, null,
                    trimTo(source, 40),
                    null, null);
            if (affected > 0) {
                eventPublisher.publish(new BehaviorEventMessage(
                        eventId, userId, normalizedType,
                        trimTo(resolvedTargetType, 30),
                        trimTo(targetId, 64),
                        null, null, null, trimTo(source, 40)));
            }
        } catch (Exception ex) {
            // 不向岗位业务抛出。
            org.slf4j.LoggerFactory.getLogger(BehaviorEventServiceImpl.class)
                    .warn("服务端行为采集失败，已忽略: userId={}, type={}, targetId={}, err={}",
                            userId, eventType, targetId, ex.getMessage());
        }
    }

    @Override
    public void recordSearchEvent(Long userId, String keyword, String city, String jobType) {
        if (userId == null) {
            return;
        }
        try {
            String normalizedKeyword = trimTo(keyword, 200);
            String normalizedCity = trimTo(city, 50);
            String normalizedJobType = trimTo(jobType, 50);
            String eventId = UUID.randomUUID().toString().replace("-", "");
            int affected = eventMapper.insertIgnore(
                    eventId,
                    userId,
                    BehaviorEventType.SEARCH_JOB,
                    "SEARCH",
                    null,
                    normalizedKeyword,
                    normalizedCity,
                    normalizedJobType,
                    "SERVER_ASPECT",
                    null,
                    null);
            if (affected > 0) {
                eventPublisher.publish(new BehaviorEventMessage(
                        eventId, userId, BehaviorEventType.SEARCH_JOB, "SEARCH", null,
                        normalizedKeyword, normalizedCity, normalizedJobType,
                        "SERVER_ASPECT"));
            }
        } catch (Exception ex) {
            org.slf4j.LoggerFactory.getLogger(BehaviorEventServiceImpl.class)
                    .warn("搜索行为采集失败，已忽略: userId={}, keyword={}, err={}",
                            userId, keyword, ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserFeatureView> listMyFeatures(Long userId) {
        return eventMapper.selectFeatures(userId).stream()
                .map(row -> new UserFeatureView(
                        row.getDim(),
                        row.getValue(),
                        row.getWeight(),
                        row.getEventCount(),
                        row.getLastEventTime()))
                .toList();
    }

    private void publishAfterCommit(List<BehaviorEventMessage> messages) {
        if (messages.isEmpty()) {
            return;
        }
        List<BehaviorEventMessage> snapshot = List.copyOf(messages);
        if (!TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.isActualTransactionActive()) {
            snapshot.forEach(eventPublisher::publish);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                snapshot.forEach(eventPublisher::publish);
            }
        });
    }

    private String resolveTargetType(String eventType, String targetType) {
        if (notBlank(targetType)) {
            return targetType.trim().toUpperCase();
        }
        return switch (eventType) {
            case BehaviorEventType.VIEW_JOB,
                 BehaviorEventType.CLICK_JOB,
                 BehaviorEventType.APPLY_JOB -> TARGET_JOB;
            case BehaviorEventType.VIEW_POLICY -> "POLICY";
            case BehaviorEventType.VIEW_DASHBOARD -> "DASHBOARD";
            default -> "PAGE";
        };
    }

    private String normalizeEventId(String eventId) {
        if (notBlank(eventId)) {
            return trimTo(eventId.trim(), 64);
        }
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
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
