package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.AddEvalResultRequest;
import com.example.travel_agent.dto.CreateEvalTaskRequest;
import com.example.travel_agent.po.EvalResult;
import com.example.travel_agent.po.EvalTask;
import com.example.travel_agent.po.EvaluationCase;
import com.example.travel_agent.repository.EvalResultRepository;
import com.example.travel_agent.repository.EvalTaskRepository;
import com.example.travel_agent.service.DatasetService;
import com.example.travel_agent.service.EvalJobRunner;
import com.example.travel_agent.service.EvalService;
import com.example.travel_agent.vo.EvalLogLineVo;
import com.example.travel_agent.vo.EvalTaskPageVo;
import com.example.travel_agent.vo.Response;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.persistence.criteria.Predicate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class EvalServiceImpl implements EvalService {

    private static final int MAX_LOG_LINES = 800;

    @Autowired
    private EvalTaskRepository evalTaskRepository;

    @Autowired
    private EvalResultRepository evalResultRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EvalJobRunner evalJobRunner;

    @Autowired
    private DatasetService datasetService;

    private final ConcurrentHashMap<Long, List<EvalLogLineVo>> taskLogs = new ConcurrentHashMap<>();

    @Override
    public void appendLog(Long taskId, String message) {
        if (taskId == null) {
            return;
        }
        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
        EvalLogLineVo line = new EvalLogLineVo(ts, message);
        List<EvalLogLineVo> list = taskLogs.computeIfAbsent(taskId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) {
            list.add(line);
            while (list.size() > MAX_LOG_LINES) {
                list.remove(0);
            }
        }
    }

    @Override
    public Response<EvalTaskPageVo> getEvalTasksPage(int page, int size, String keyword, String status) {
        int p = page < 1 ? 1 : page;
        int s = size < 1 ? 20 : size;
        if (s > 100) {
            s = 100;
        }

        Specification<EvalTask> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                preds.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("agentVersion")), pattern)
                ));
            }
            if (StringUtils.hasText(status) && !"all".equalsIgnoreCase(status.trim())) {
                preds.add(cb.equal(cb.lower(root.get("status")), status.trim().toLowerCase()));
            }
            if (preds.isEmpty()) {
                return cb.conjunction();
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };

        Page<EvalTask> resultPage = evalTaskRepository.findAll(
                spec,
                PageRequest.of(p - 1, s, Sort.by(Sort.Direction.DESC, "createdTime"))
        );

        EvalTaskPageVo vo = new EvalTaskPageVo();
        vo.setContent(resultPage.getContent());
        vo.setTotal(resultPage.getTotalElements());
        vo.setPage(p);
        vo.setSize(s);
        vo.setTotalPages(resultPage.getTotalPages());
        return Response.buildSuccess(vo);
    }

    @Override
    public Response<List<EvalLogLineVo>> getEvalTaskLogs(Long evalTaskId) {
        if (evalTaskId == null) {
            return Response.buildFailure("evalTaskId 不能为空", "400");
        }
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }
        List<EvalLogLineVo> src = taskLogs.get(evalTaskId);
        if (src == null || src.isEmpty()) {
            return Response.buildSuccess(Collections.emptyList());
        }
        synchronized (src) {
            return Response.buildSuccess(new ArrayList<>(src));
        }
    }

    @Override
    public Response<EvalTask> createEvalTask(CreateEvalTaskRequest request) {
        try {
            EvalTask evalTask = new EvalTask();
            evalTask.setName(request.getName());
            evalTask.setAgentVersion(request.getAgentVersion());
            evalTask.setDatasetId(request.getDatasetId());
            evalTask.setCreatedBy(request.getCreatedBy());
            evalTask.setStatus("pending");

            if (request.getMetrics() != null) {
                evalTask.setMetrics(objectMapper.writeValueAsString(request.getMetrics()));
            }

            if (request.getConfig() != null) {
                evalTask.setConfig(objectMapper.writeValueAsString(request.getConfig()));
            }

            EvalTask saved = evalTaskRepository.save(evalTask);
            appendLog(saved.getId(), "[INFO] 评测任务已创建 · name=" + saved.getName() + " · agent=" + saved.getAgentVersion() + " · datasetId=" + saved.getDatasetId());
            appendLog(saved.getId(), "[INFO] 当前状态: pending，等待调度开始评测。");
            return Response.buildSuccess(saved);
        } catch (JsonProcessingException e) {
            return Response.buildFailure("JSON处理错误: " + e.getMessage(), "500");
        } catch (Exception e) {
            return Response.buildFailure("创建评测任务失败: " + e.getMessage(), "500");
        }
    }

    @Override
    public Response<EvalTask> getEvalTask(Long evalTaskId) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }
        return Response.buildSuccess(taskOpt.get());
    }

    @Override
    public Response<List<EvalTask>> getAllEvalTasks() {
        List<EvalTask> tasks = evalTaskRepository.findAll();
        return Response.buildSuccess(tasks);
    }

    @Override
    public Response<List<EvalTask>> getUserEvalTasks(Long createdBy) {
        List<EvalTask> tasks = evalTaskRepository.findByCreatedBy(createdBy);
        return Response.buildSuccess(tasks);
    }

    @Override
    public Response<Void> startEvalTask(Long evalTaskId) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }
        EvalTask task = taskOpt.get();
        String st = task.getStatus();
        if (st != null && !"pending".equalsIgnoreCase(st.trim())) {
            return Response.buildFailure("仅待开始(pending)的任务可调用开始评测（API 3.2.5）", "400");
        }

        // 前置校验：检查数据集下是否有用例
        if (task.getDatasetId() == null) {
            return Response.buildFailure("评测任务未关联数据集，无法启动", "400");
        }
        List<EvaluationCase> cases = datasetService.getCasesByDatasetId(task.getDatasetId().intValue());
        if (cases == null || cases.isEmpty()) {
            return Response.buildFailure("数据集下没有用例，无法启动评测。请先为数据集添加评测用例", "400");
        }

        task.setStatus("running");
        task.setStartedTime(new Date());
        evalTaskRepository.save(task);
        appendLog(evalTaskId, "[INFO] ====== 评测开始 · 状态切换为 running ======");
        appendLog(evalTaskId, "[INFO] startedTime=" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(task.getStartedTime()));
        appendLog(evalTaskId, "[INFO] 已调度异步批跑：按数据集用例依次调用规划 Agent，完成后写入结果并 finish。");
        evalJobRunner.runEvalAsync(evalTaskId);
        return Response.buildSuccess(null);
    }

    @Override
    public Response<Void> failEvalTask(Long evalTaskId, String message) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }
        EvalTask task = taskOpt.get();
        task.setStatus("failed");
        task.setFinishedTime(new Date());
        evalTaskRepository.save(task);
        appendLog(evalTaskId, "[ERROR] 评测失败: " + (message == null ? "" : message));
        return Response.buildSuccess(null);
    }

    @Override
    public Response<Void> finishEvalTask(Long evalTaskId) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }
        EvalTask task = taskOpt.get();
        task.setStatus("completed");
        task.setFinishedTime(new Date());
        evalTaskRepository.save(task);
        appendLog(evalTaskId, "[INFO] ====== Infer Finished · 状态切换为 completed ======");
        appendLog(evalTaskId, "[INFO] finishedTime=" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(task.getFinishedTime()));
        return Response.buildSuccess(null);
    }

    @Override
    public Response<Void> addEvalResult(AddEvalResultRequest request) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(request.getEvalTaskId());
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }

        EvalResult result = new EvalResult();
        result.setEvalTaskId(request.getEvalTaskId());
        result.setCaseId(request.getCaseId());
        result.setOutputPlan(request.getOutputPlan());
        result.setSuccess(request.getSuccess());
        result.setResponseTime(request.getResponseTime());
        result.setTokenUsage(request.getTokenUsage());
        result.setRagasFaithfulness(request.getRagasFaithfulness());
        result.setRagasRelevancy(request.getRagasRelevancy());
        result.setTraceJson(request.getTraceJson());
        result.setRagasFeedback(request.getRagasFeedback());

        evalResultRepository.save(result);
        appendLog(
                request.getEvalTaskId(),
                "[RESULT] caseId=" + request.getCaseId()
                        + " · success=" + request.getSuccess()
                        + " · faithfulness=" + request.getRagasFaithfulness()
                        + " · relevancy=" + request.getRagasRelevancy()
        );
        return Response.buildSuccess(null);
    }

    @Override
    public Response<List<EvalResult>> getEvalResults(Long evalTaskId) {
        List<EvalResult> results = evalResultRepository.findByEvalTaskId(evalTaskId);
        return Response.buildSuccess(results);
    }

    @Override
    @Transactional
    public Response<Void> deleteEvalTask(Long evalTaskId) {
        Optional<EvalTask> taskOpt = evalTaskRepository.findById(evalTaskId);
        if (!taskOpt.isPresent()) {
            return Response.buildFailure("评测任务不存在", "404");
        }

        evalResultRepository.deleteByEvalTaskId(evalTaskId);
        evalTaskRepository.deleteById(evalTaskId);
        taskLogs.remove(evalTaskId);
        return Response.buildSuccess(null);
    }
}
