package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.JsonNode;

public class PlanTraceRequest {
    @JsonAlias("task_id")
    private String taskId;

    private JsonNode events;

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public JsonNode getEvents() {
        return events;
    }

    public void setEvents(JsonNode events) {
        this.events = events;
    }
}
