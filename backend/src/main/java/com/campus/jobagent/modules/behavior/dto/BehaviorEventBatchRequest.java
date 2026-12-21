package com.campus.jobagent.modules.behavior.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 行为事件批量上报请求，单次最多 50 条。
 */
public class BehaviorEventBatchRequest {

    @NotEmpty(message = "events 不能为空")
    @Size(max = 50, message = "单次最多上报 50 条行为事件")
    @Valid
    private List<BehaviorEventRequest> events;

    public List<BehaviorEventRequest> getEvents() {
        return events;
    }

    public void setEvents(List<BehaviorEventRequest> events) {
        this.events = events;
    }
}
