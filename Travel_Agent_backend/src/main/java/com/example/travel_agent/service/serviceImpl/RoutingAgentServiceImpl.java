package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.AgentPlanRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.AgentManagerService;
import com.example.travel_agent.service.AgentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 混合路由 Agent 服务
 * 根据配置和请求参数选择使用哪种Agent模式：
 * - pipeline: 传统固定流水线模式（原AgentServiceImpl）
 * - react: ReAct多轮推理动态工具调用模式（ReActAgentServiceImpl）
 *
 * 通过配置文件 travel.agents 配置不同Agent版本，支持A/B测试
 */
@Service
@Primary
public class RoutingAgentServiceImpl implements AgentService {

    private final AgentService pipelineAgent;
    private final AgentService reActAgent;
    private final AgentManagerService agentManagerService;

    @Autowired
    public RoutingAgentServiceImpl(
            @Qualifier("agentServiceImpl") AgentService pipelineAgent,
            @Qualifier("reActAgentService") AgentService reActAgent,
            AgentManagerService agentManagerService) {
        this.pipelineAgent = pipelineAgent;
        this.reActAgent = reActAgent;
        this.agentManagerService = agentManagerService;
    }

    /**
     * 根据agentVersion选择对应的Agent实现
     * 规则：
     * - 如果agentVersion包含"react"或"ReAct"，使用ReAct模式
     * - 如果agentVersion是"pipeline"，使用固定流水线
     * - 默认为固定流水线（向后兼容）
     */
    private AgentService selectAgent(String agentVersion) {
        if (agentVersion != null && !agentVersion.isEmpty()) {
            String lower = agentVersion.toLowerCase();
            if (lower.contains("react")) {
                return reActAgent;
            }
            if (lower.contains("pipeline")) {
                return pipelineAgent;
            }
        }
        // 默认：可以根据配置决定默认模式，这里保持向后兼容使用pipeline
        return pipelineAgent;
    }

    @Override
    public Map<String, Object> createPlan(User user, AgentPlanRequest request) {
        AgentService agent = selectAgent(request.getAgentVersion());
        return agent.createPlan(user, request);
    }

    @Override
    public SseEmitter subscribePlanStream(String taskId, String token) {
        // taskId 中不携带agent信息，需要从任务中读取？
        // 这里直接由下游处理，因为订阅连接建立后实际执行在那里处理
        // 实际上createPlan已经路由到正确agent，所以subscribe也会对应到正确的实现
        // 这里我们需要知道task属于哪个agent模式，但任务信息中没有存储，所以：
        // 让当前实现始终走pipeline的订阅流程，但实际执行已经在createPlan时异步执行了
        // 对于ReAct模式，createPlan时已经启动异步执行，这里只是连接推送
        return pipelineAgent.subscribePlanStream(taskId, token);
    }

    @Override
    public Map<String, Object> runPlanSynchronously(User user, String sessionId, String inputQuery, String agentVersion) {
        AgentService agent = selectAgent(agentVersion);
        return agent.runPlanSynchronously(user, sessionId, inputQuery, agentVersion);
    }
}