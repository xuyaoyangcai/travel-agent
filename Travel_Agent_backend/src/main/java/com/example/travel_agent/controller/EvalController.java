package com.example.travel_agent.controller;

import com.example.travel_agent.dto.AddEvalResultRequest;
import com.example.travel_agent.dto.CreateEvalTaskRequest;
import com.example.travel_agent.po.EvalResult;
import com.example.travel_agent.po.EvalTask;
import com.example.travel_agent.service.AgentManagerService;
import com.example.travel_agent.service.EvalService;
import com.example.travel_agent.vo.EvalLogLineVo;
import com.example.travel_agent.vo.EvalTaskPageVo;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/eval")
public class EvalController {

    @Autowired
    private EvalService evalService;

    @Autowired
    private AgentManagerService agentManagerService;

    /**
     * 获取可用 Agent 列表
     * GET /api/eval/agents
     */
    @GetMapping("/agents")
    public Response<List<Map<String, String>>> getAvailableAgents() {
        return Response.buildSuccess(agentManagerService.getAvailableAgents());
    }

    /**
     * 3.2.1 创建评测任务
     * POST /api/eval/create
     */
    @PostMapping("/create")
    public Response<EvalTask> createEvalTask(@RequestBody CreateEvalTaskRequest request) {
        return evalService.createEvalTask(request);
    }

    /**
     * 3.2.2 获取评测任务详情
     * GET /api/eval/get?evalTaskId=1
     */
    @GetMapping("/get")
    public Response<EvalTask> getEvalTask(@RequestParam Long evalTaskId) {
        return evalService.getEvalTask(evalTaskId);
    }

    /**
     * 3.2.3 获取所有评测任务列表
     * GET /api/eval/list
     */
    @GetMapping("/list")
    public Response<List<EvalTask>> getAllEvalTasks() {
        return evalService.getAllEvalTasks();
    }

    /**
     * 分页获取评测任务列表（page 从 1 开始；keyword 匹配任务名或 agent 版本；status=all 表示不限）
     * GET /api/eval/page?page=1&size=20&keyword=&status=all
     */
    @GetMapping("/page")
    public Response<EvalTaskPageVo> getEvalTasksPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "all") String status
    ) {
        return evalService.getEvalTasksPage(page, size, keyword, status);
    }

    /**
     * 获取评测任务执行日志（内存缓冲，服务重启后清空）
     */
    @GetMapping("/logs")
    public Response<List<EvalLogLineVo>> getEvalLogs(@RequestParam Long evalTaskId) {
        return evalService.getEvalTaskLogs(evalTaskId);
    }

    /**
     * 3.2.4 获取用户创建的评测任务
     * GET /api/eval/user-list?createdBy=1
     */
    @GetMapping("/user-list")
    public Response<List<EvalTask>> getUserEvalTasks(@RequestParam Long createdBy) {
        return evalService.getUserEvalTasks(createdBy);
    }

    /**
     * 3.2.5 开始评测任务
     * POST /api/eval/start?evalTaskId=1
     */
    @PostMapping("/start")
    public Response<Void> startEvalTask(@RequestParam Long evalTaskId) {
        return evalService.startEvalTask(evalTaskId);
    }

    /**
     * 3.2.6 完成评测任务
     * POST /api/eval/finish?evalTaskId=1
     */
    @PostMapping("/finish")
    public Response<Void> finishEvalTask(@RequestParam Long evalTaskId) {
        return evalService.finishEvalTask(evalTaskId);
    }

    /**
     * 3.2.7 添加单个评测结果
     * POST /api/eval/add-result
     */
    @PostMapping("/add-result")
    public Response<Void> addEvalResult(@RequestBody AddEvalResultRequest request) {
        return evalService.addEvalResult(request);
    }

    /**
     * 3.2.8 获取评测任务所有结果
     * GET /api/eval/results?evalTaskId=1
     */
    @GetMapping("/results")
    public Response<List<EvalResult>> getEvalResults(@RequestParam Long evalTaskId) {
        return evalService.getEvalResults(evalTaskId);
    }

    /**
     * 3.2.9 删除评测任务
     * DELETE /api/eval/delete?evalTaskId=1
     */
    @DeleteMapping("/delete")
    public Response<Void> deleteEvalTask(@RequestParam Long evalTaskId) {
        return evalService.deleteEvalTask(evalTaskId);
    }
}
