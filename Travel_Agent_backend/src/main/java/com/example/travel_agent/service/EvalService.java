package com.example.travel_agent.service;

import com.example.travel_agent.dto.AddEvalResultRequest;
import com.example.travel_agent.dto.CreateEvalTaskRequest;
import com.example.travel_agent.po.EvalResult;
import com.example.travel_agent.po.EvalTask;
import com.example.travel_agent.vo.EvalLogLineVo;
import com.example.travel_agent.vo.EvalTaskPageVo;
import com.example.travel_agent.vo.Response;

import java.util.List;

public interface EvalService {
    Response<EvalTask> createEvalTask(CreateEvalTaskRequest request);
    Response<EvalTask> getEvalTask(Long evalTaskId);
    Response<List<EvalTask>> getAllEvalTasks();

    /**
     * 分页查询评测任务（关键词匹配任务名或 Agent 版本；status 传 all 或不传表示不限）
     */
    Response<EvalTaskPageVo> getEvalTasksPage(int page, int size, String keyword, String status);

    Response<List<EvalLogLineVo>> getEvalTaskLogs(Long evalTaskId);

    Response<List<EvalTask>> getUserEvalTasks(Long createdBy);
    Response<Void> startEvalTask(Long evalTaskId);

    /** 将任务标记为 failed 并记录结束时间（评测执行失败时调用） */
    Response<Void> failEvalTask(Long evalTaskId, String message);

    Response<Void> finishEvalTask(Long evalTaskId);
    Response<Void> addEvalResult(AddEvalResultRequest request);
    Response<List<EvalResult>> getEvalResults(Long evalTaskId);
    Response<Void> deleteEvalTask(Long evalTaskId);

    /** 向任务执行日志追加一条记录 */
    void appendLog(Long evalTaskId, String message);
}
