package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class PlanCompleteRequest {
    @JsonAlias("task_id")
    private String taskId;

    @JsonAlias("final_plan")
    private String finalPlan;

    @JsonAlias("total_steps")
    private Integer totalSteps;

    @JsonAlias("total_tokens")
    private Integer totalTokens;

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getFinalPlan() {
        return finalPlan;
    }

    public void setFinalPlan(String finalPlan) {
        this.finalPlan = finalPlan;
    }

    public Integer getTotalSteps() {
        return totalSteps;
    }

    public void setTotalSteps(Integer totalSteps) {
        this.totalSteps = totalSteps;
    }

    public Integer getTotalTokens() {
        return totalTokens;
    }

    public void setTotalTokens(Integer totalTokens) {
        this.totalTokens = totalTokens;
    }
}
