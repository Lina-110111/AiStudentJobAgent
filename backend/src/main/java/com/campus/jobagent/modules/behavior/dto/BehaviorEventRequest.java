package com.campus.jobagent.modules.behavior.dto;

import jakarta.validation.constraints.Size;

/**
 * 单条行为事件上报内容。
 * 注意：不包含 userId —— 用户身份只能来自 JWT，禁止客户端指定或回退默认用户。
 */
public class BehaviorEventRequest {

    /** 客户端生成的事件ID（可选）；为空时由服务端生成，用于幂等去重。 */
    @Size(max = 64)
    private String eventId;

    @Size(max = 40)
    private String eventType;

    @Size(max = 30)
    private String targetType;

    @Size(max = 64)
    private String targetId;

    @Size(max = 200)
    private String keyword;

    @Size(max = 50)
    private String city;

    @Size(max = 50)
    private String jobType;

    @Size(max = 40)
    private String source;

    @Size(max = 64)
    private String sessionId;

    @Size(max = 1000)
    private String metadata;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getTargetType() {
        return targetType;
    }

    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getJobType() {
        return jobType;
    }

    public void setJobType(String jobType) {
        this.jobType = jobType;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }
}
