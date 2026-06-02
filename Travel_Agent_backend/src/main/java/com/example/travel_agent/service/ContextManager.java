package com.example.travel_agent.service;

import com.example.travel_agent.po.PlanTask;

import java.util.List;

public interface ContextManager {
    int estimateTokens(String text);

    String buildSessionHistory(List<PlanTask> sessionTasks, String currentTaskId, Integer userId);
}
