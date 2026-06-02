package com.example.travel_agent.service;

import com.example.travel_agent.dto.PlanCompleteRequest;
import com.example.travel_agent.dto.PlanCreateRequest;
import com.example.travel_agent.dto.PlanStatusRequest;
import com.example.travel_agent.dto.PlanTraceRequest;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.PlanTrace;

import java.util.List;
import java.util.Map;

public interface PlanTaskService {
    PlanTask createTask(PlanCreateRequest request);

    PlanTask createTask(Integer userId, String sessionId, String inputQuery);

    PlanTask getTask(String taskId);

    List<PlanTask> getUserTasks(Integer userId);

    List<PlanTask> getSessionTasks(String sessionId, Integer userId);

    PlanTask updateStatus(PlanStatusRequest request);

    PlanTask updateIntent(String taskId, Object intent);

    PlanTask completeTask(PlanCompleteRequest request);

    PlanTrace saveTrace(PlanTraceRequest request);

    PlanTrace saveTrace(String taskId, Object events);

    PlanTrace getTrace(String taskId);

    Map<String, Object> getHistory(Integer userId, int page, int size);

    Map<String, Object> getHistoryDetail(Integer userId, String taskId);
}
