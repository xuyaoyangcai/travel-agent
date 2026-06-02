package com.example.travel_agent.controller;

import com.example.travel_agent.dto.PlanCompleteRequest;
import com.example.travel_agent.dto.PlanCreateRequest;
import com.example.travel_agent.dto.PlanStatusRequest;
import com.example.travel_agent.dto.PlanTraceRequest;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.PlanTaskService;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plan")
public class PlanTaskController {
    private final PlanTaskService planTaskService;
    private final TokenUtil tokenUtil;

    @Autowired
    public PlanTaskController(PlanTaskService planTaskService, TokenUtil tokenUtil) {
        this.planTaskService = planTaskService;
        this.tokenUtil = tokenUtil;
    }

    @PostMapping("/create")
    public Response<?> create(@RequestHeader("token") String token,
                              @RequestBody PlanCreateRequest request) {
        User user = requireUser(token);
        if (user == null) {
            return Response.buildFailure("无效的token", "401");
        }
        if (request.getUserId() == null) {
            request.setUserId(user.getId());
        }
        if (!request.getUserId().equals(user.getId())) {
            return Response.buildFailure("无权为其他用户创建任务", "403");
        }
        try {
            return Response.buildSuccess(planTaskService.createTask(request));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/get")
    public Response<?> get(@RequestHeader(value = "token", required = false) String token,
                           @RequestParam String taskId) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        try {
            PlanTask task = planTaskService.getTask(taskId);
            if (!owns(user, task)) {
                return forbidden();
            }
            return Response.buildSuccess(task);
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "404");
        }
    }

    @GetMapping("/user-tasks")
    public Response<?> userTasks(@RequestHeader(value = "token", required = false) String token,
                                 @RequestParam Integer userId) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        if (!user.getId().equals(userId)) {
            return forbidden();
        }
        try {
            return Response.buildSuccess(planTaskService.getUserTasks(userId));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/session-tasks")
    public Response<?> sessionTasks(@RequestHeader(value = "token", required = false) String token,
                                    @RequestParam String sessionId,
                                    @RequestParam(value = "userId", required = false) Integer userId) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        Integer queryUserId = userId == null ? user.getId() : userId;
        if (!user.getId().equals(queryUserId)) {
            return forbidden();
        }
        try {
            return Response.buildSuccess(planTaskService.getSessionTasks(sessionId, queryUserId));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/update-status")
    public Response<?> updateStatus(@RequestHeader(value = "token", required = false) String token,
                                    @RequestBody PlanStatusRequest request) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        try {
            if (request == null || isBlank(request.getTaskId())) {
                return Response.buildFailure("任务ID不能为空", "400");
            }
            if (!owns(user, planTaskService.getTask(request.getTaskId()))) {
                return forbidden();
            }
            return Response.buildSuccess(planTaskService.updateStatus(request));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/complete")
    public Response<?> complete(@RequestHeader(value = "token", required = false) String token,
                                @RequestBody PlanCompleteRequest request) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        try {
            if (request == null || isBlank(request.getTaskId())) {
                return Response.buildFailure("任务ID不能为空", "400");
            }
            if (!owns(user, planTaskService.getTask(request.getTaskId()))) {
                return forbidden();
            }
            return Response.buildSuccess(planTaskService.completeTask(request));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/save-trace")
    public Response<?> saveTrace(@RequestHeader(value = "token", required = false) String token,
                                 @RequestBody PlanTraceRequest request) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        try {
            if (request == null || isBlank(request.getTaskId())) {
                return Response.buildFailure("任务ID不能为空", "400");
            }
            if (!owns(user, planTaskService.getTask(request.getTaskId()))) {
                return forbidden();
            }
            return Response.buildSuccess(planTaskService.saveTrace(request));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/get-trace")
    public Response<?> getTrace(@RequestHeader(value = "token", required = false) String token,
                                @RequestParam String taskId) {
        User user = requireUser(token);
        if (user == null) {
            return unauthorized();
        }
        try {
            if (!owns(user, planTaskService.getTask(taskId))) {
                return forbidden();
            }
            return Response.buildSuccess(planTaskService.getTrace(taskId));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "404");
        }
    }

    private Response<?> unauthorized() {
        return Response.buildFailure("无效的token", "401");
    }

    private Response<?> forbidden() {
        return Response.buildFailure("无权访问该任务", "403");
    }

    private boolean owns(User user, PlanTask task) {
        return user != null && task != null && user.getId().equals(task.getUserId());
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private User requireUser(String token) {
        if (token == null || !tokenUtil.verifyToken(token)) {
            return null;
        }
        return tokenUtil.getUser(token);
    }
}
