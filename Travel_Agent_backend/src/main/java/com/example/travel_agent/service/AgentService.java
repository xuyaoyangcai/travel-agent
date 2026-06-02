package com.example.travel_agent.service;

import com.example.travel_agent.dto.AgentPlanRequest;
import com.example.travel_agent.po.User;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

public interface AgentService {
    Map<String, Object> createPlan(User user, AgentPlanRequest request);

    SseEmitter subscribePlanStream(String taskId, String token);

    /**
     * 同步执行单条旅行规划（用于评测批跑），会写入 plan_tasks / trace，不经 SSE。
     * @param agentVersion 评测时选择的 Agent 标识（对应 AgentManagerService 中的 id），可为 null
     */
    Map<String, Object> runPlanSynchronously(User user, String sessionId, String inputQuery, String agentVersion);
}
