package com.example.travel_agent.service;

import com.example.travel_agent.dto.AddEvalResultRequest;
import com.example.travel_agent.po.EvalTask;
import com.example.travel_agent.po.EvaluationCase;
import com.example.travel_agent.po.User;
import com.example.travel_agent.repository.EvalTaskRepository;
import com.example.travel_agent.repository.UserRepository;
import com.example.travel_agent.vo.Response;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 评测批跑：在 {@code POST /api/eval/start} 之后异步执行，按 API 文档写入 {@code add-result} 并 {@code finish}。
 */
@Component
public class EvalJobRunner {

    @Autowired
    private EvalTaskRepository evalTaskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DatasetService datasetService;

    @Autowired
    private AgentService agentService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RagasService ragasService;

    @Autowired
    @Lazy
    private EvalService evalService;

    @Async
    public void runEvalAsync(Long evalTaskId) {
        try {
            runEvalInternal(evalTaskId);
        } catch (Exception e) {
            evalService.failEvalTask(evalTaskId, "评测执行异常: " + e.getMessage());
        }
    }

    private void runEvalInternal(Long evalTaskId) {
        Optional<EvalTask> opt = evalTaskRepository.findById(evalTaskId);
        if (!opt.isPresent()) {
            return;
        }
        EvalTask task = opt.get();
        if (!"running".equalsIgnoreCase(String.valueOf(task.getStatus()))) {
            return;
        }

        Optional<User> userOpt = userRepository.findById(task.getCreatedBy().intValue());
        if (!userOpt.isPresent()) {
            evalService.failEvalTask(evalTaskId, "创建者用户不存在，无法代跑规划");
            return;
        }
        User user = userOpt.get();

        List<EvaluationCase> cases = datasetService.getCasesByDatasetId(task.getDatasetId().intValue());
        if (cases == null || cases.isEmpty()) {
            evalService.failEvalTask(evalTaskId, "数据集下没有用例，无法评测");
            return;
        }

        // 更新用例总数
        task.setTotalCases(cases.size());
        task.setCompletedCases(0);
        evalTaskRepository.save(task);

        boolean anyFail = false;
        int completed = 0;
        for (EvaluationCase c : cases) {
            evalService.appendLog(evalTaskId, "[INFO] 开始处理用例 caseId=" + c.getCaseId() + " · query=" + truncate(c.getInputQuery(), 80));

            String sessionId = "eval_" + evalTaskId + "_case_" + c.getCaseId();
            Map<String, Object> run = agentService.runPlanSynchronously(user, sessionId, c.getInputQuery(), task.getAgentVersion());
            boolean ok = Boolean.TRUE.equals(run.get("success"));
            String plan = run.get("finalPlan") == null ? "" : String.valueOf(run.get("finalPlan"));
            Number rt = (Number) run.get("responseTime");
            Number tokens = (Number) run.get("totalTokens");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> events = (List<Map<String, Object>>) run.get("events");

            // 调用 Ragas 真实评估
            Map<String, Object> ragasResult = ragasService.evaluate(
                    c.getInputQuery(), plan,
                    c.getExpectedDestination(), c.getExpectedDays()
            );
            Float faith = (Float) ragasResult.get("faithfulness");
            Float rel = (Float) ragasResult.get("relevancy");
            String feedback = (String) ragasResult.get("feedback");

            AddEvalResultRequest req = new AddEvalResultRequest();
            req.setEvalTaskId(evalTaskId);
            req.setCaseId(c.getCaseId().longValue());
            req.setOutputPlan(plan);
            req.setSuccess(ok);
            req.setResponseTime(rt == null ? null : rt.floatValue());
            req.setTokenUsage(tokens == null ? null : tokens.intValue());
            req.setRagasFaithfulness(faith);
            req.setRagasRelevancy(rel);
            req.setTraceJson(buildTraceJson(events));
            if (feedback != null && !feedback.isEmpty()) {
                req.setRagasFeedback(feedback);
            }
            if (!ok && run.get("error") != null) {
                String errFeedback = String.valueOf(run.get("error"));
                req.setRagasFeedback((req.getRagasFeedback() != null ? req.getRagasFeedback() + "; " : "") + errFeedback);
            }

            Response<Void> addRes = evalService.addEvalResult(req);
            if (addRes == null || !"200".equals(addRes.getCode())) {
                anyFail = true;
                completed++;
                break;
            }

            // 更新进度
            completed++;
            task.setCompletedCases(completed);
            evalTaskRepository.save(task);
            evalService.appendLog(evalTaskId, "[PROGRESS] " + completed + "/" + cases.size() + " 用例已完成");

            if (!ok) {
                anyFail = true;
            }
        }

        if (anyFail) {
            evalService.failEvalTask(evalTaskId, "部分或全部用例执行失败");
        } else {
            evalService.finishEvalTask(evalTaskId);
        }
    }

    private String buildTraceJson(List<Map<String, Object>> events) {
        if (events == null || events.isEmpty()) {
            return null;
        }
        try {
            List<Map<String, String>> steps = new ArrayList<>();
            for (Map<String, Object> ev : events) {
                String t = String.valueOf(ev.get("type"));
                @SuppressWarnings("unchecked")
                Map<String, Object> payload = (Map<String, Object>) ev.get("data");
                if (payload == null) {
                    continue;
                }
                Map<String, String> step = new LinkedHashMap<>();
                if ("thought".equals(t)) {
                    step.put("type", "thought");
                    Object c = payload.get("content");
                    step.put("content", c == null ? "" : String.valueOf(c));
                    steps.add(step);
                } else if ("action".equals(t)) {
                    step.put("type", "action");
                    String tool = String.valueOf(payload.get("tool"));
                    String input = String.valueOf(payload.get("input"));
                    step.put("content", "调用工具 " + tool + " · 输入: " + input);
                    steps.add(step);
                } else if ("observation".equals(t)) {
                    step.put("type", "observation");
                    String r = String.valueOf(payload.get("result"));
                    if (r.length() > 600) {
                        r = r.substring(0, 600) + "…";
                    }
                    step.put("content", r);
                    steps.add(step);
                }
            }
            return objectMapper.writeValueAsString(steps);
        } catch (Exception e) {
            return null;
        }
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen) + "…";
    }
}
