package com.example.travel_agent.controller;

import com.example.travel_agent.dto.AgentPlanRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.AgentService;
import com.example.travel_agent.service.PlanTaskService;
import com.example.travel_agent.service.TravelToolService;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@RestController
@RequestMapping("/api/agent")
public class AgentController {
    private final AgentService agentService;
    private final PlanTaskService planTaskService;
    private final TravelToolService travelToolService;
    private final TokenUtil tokenUtil;

    @Autowired
    public AgentController(AgentService agentService,
                           PlanTaskService planTaskService,
                           TravelToolService travelToolService,
                           TokenUtil tokenUtil) {
        this.agentService = agentService;
        this.planTaskService = planTaskService;
        this.travelToolService = travelToolService;
        this.tokenUtil = tokenUtil;
    }

    @PostMapping("/plan")
    public Response<?> createPlan(@RequestHeader("token") String token,
                                  @RequestBody AgentPlanRequest request) {
        User user = requireUser(token);
        if (user == null) {
            return Response.buildFailure("无效的token", "401");
        }
        try {
            return Response.buildSuccess(agentService.createPlan(user, request));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping(value = "/plan/{taskId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String taskId,
                             @RequestParam("token") String token) {
        return agentService.subscribePlanStream(taskId, token);
    }

    @GetMapping("/history")
    public Response<?> history(@RequestHeader("token") String token,
                               @RequestParam(value = "page", defaultValue = "1") int page,
                               @RequestParam(value = "size", defaultValue = "10") int size) {
        User user = requireUser(token);
        if (user == null) {
            return Response.buildFailure("无效的token", "401");
        }
        return Response.buildSuccess(planTaskService.getHistory(user.getId(), page, size));
    }

    @GetMapping("/history/{taskId}")
    public Response<?> historyDetail(@RequestHeader("token") String token,
                                     @PathVariable String taskId) {
        User user = requireUser(token);
        if (user == null) {
            return Response.buildFailure("无效的token", "401");
        }
        try {
            return Response.buildSuccess(planTaskService.getHistoryDetail(user.getId(), taskId));
        } catch (RuntimeException e) {
            String code = "无权访问该任务".equals(e.getMessage()) ? "403" : "404";
            return Response.buildFailure(e.getMessage(), code);
        }
    }

    @PostMapping("/tools/{toolName}")
    public Response<?> callTool(@RequestHeader("token") String token,
                                @PathVariable String toolName,
                                @RequestBody Map<String, Object> params) {
        User user = requireUser(token);
        if (user == null) {
            return Response.buildFailure("无效的token", "401");
        }
        try {
            return Response.buildSuccess(travelToolService.callTool(toolName, params, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    private User requireUser(String token) {
        if (token == null || !tokenUtil.verifyToken(token)) {
            return null;
        }
        return tokenUtil.getUser(token);
    }
}
