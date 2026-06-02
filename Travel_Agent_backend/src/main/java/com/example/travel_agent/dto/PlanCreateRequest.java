package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public class PlanCreateRequest {
    @JsonAlias("user_id")
    private Integer userId;

    @JsonAlias("session_id")
    private String sessionId;

    @JsonAlias("input_query")
    private String inputQuery;

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getInputQuery() {
        return inputQuery;
    }

    public void setInputQuery(String inputQuery) {
        this.inputQuery = inputQuery;
    }
}
