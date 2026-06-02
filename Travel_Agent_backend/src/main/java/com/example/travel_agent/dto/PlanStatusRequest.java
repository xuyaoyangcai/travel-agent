package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class PlanStatusRequest {
    @JsonAlias("task_id")
    private String taskId;

    private String status;

    @JsonAlias("error_message")
    private String errorMessage;

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
