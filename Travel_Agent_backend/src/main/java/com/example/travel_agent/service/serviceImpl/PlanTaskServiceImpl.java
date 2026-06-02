package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.PlanCompleteRequest;
import com.example.travel_agent.dto.PlanCreateRequest;
import com.example.travel_agent.dto.PlanStatusRequest;
import com.example.travel_agent.dto.PlanTraceRequest;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.PlanTrace;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.repository.PlanTraceRepository;
import com.example.travel_agent.service.PlanTaskService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

@Service
public class PlanTaskServiceImpl implements PlanTaskService {
    private static final Set<String> ALLOWED_STATUS = new HashSet<String>(
            Arrays.asList("pending", "running", "completed", "failed", "interrupted")
    );

    private final PlanTaskRepository planTaskRepository;
    private final PlanTraceRepository planTraceRepository;
    private final ObjectMapper objectMapper;

    @Autowired
    public PlanTaskServiceImpl(PlanTaskRepository planTaskRepository,
                               PlanTraceRepository planTraceRepository,
                               ObjectMapper objectMapper) {
        this.planTaskRepository = planTaskRepository;
        this.planTraceRepository = planTraceRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public PlanTask createTask(PlanCreateRequest request) {
        if (request == null) {
            throw new RuntimeException("请求不能为空");
        }
        return createTask(request.getUserId(), request.getSessionId(), request.getInputQuery());
    }

    @Override
    public PlanTask createTask(Integer userId, String sessionId, String inputQuery) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        if (inputQuery == null || inputQuery.trim().isEmpty()) {
            throw new RuntimeException("用户输入不能为空");
        }

        PlanTask task = new PlanTask();
        task.setTaskId(generateId("plan"));
        task.setUserId(userId);
        task.setSessionId(sessionId);
        task.setInputQuery(inputQuery.trim());
        task.setStatus("pending");
        task.setTotalSteps(0);
        task.setTotalTokens(0);
        return planTaskRepository.save(task);
    }

    @Override
    public PlanTask getTask(String taskId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new RuntimeException("任务ID不能为空");
        }
        return planTaskRepository.findById(taskId).orElseThrow(() -> new RuntimeException("任务不存在"));
    }

    @Override
    public List<PlanTask> getUserTasks(Integer userId) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        return planTaskRepository.findByUserIdOrderByCreatedTimeDesc(userId);
    }

    @Override
    public List<PlanTask> getSessionTasks(String sessionId, Integer userId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        if (userId == null) {
            return planTaskRepository.findBySessionIdOrderByCreatedTimeAsc(sessionId);
        }
        return planTaskRepository.findBySessionIdAndUserIdOrderByCreatedTimeAsc(sessionId, userId);
    }

    @Override
    public PlanTask updateStatus(PlanStatusRequest request) {
        if (request == null) {
            throw new RuntimeException("请求不能为空");
        }
        String status = request.getStatus();
        if (status == null || !ALLOWED_STATUS.contains(status)) {
            throw new RuntimeException("任务状态不合法");
        }
        PlanTask task = getTask(request.getTaskId());
        task.setStatus(status);
        task.setErrorMessage(request.getErrorMessage());
        if ("completed".equals(status) || "failed".equals(status) || "interrupted".equals(status)) {
            task.setCompletedTime(new Date());
        }
        return planTaskRepository.save(task);
    }

    @Override
    public PlanTask updateIntent(String taskId, Object intent) {
        PlanTask task = getTask(taskId);
        task.setIntentJson(toJson(intent));
        return planTaskRepository.save(task);
    }

    @Override
    public PlanTask completeTask(PlanCompleteRequest request) {
        if (request == null) {
            throw new RuntimeException("请求不能为空");
        }
        PlanTask task = getTask(request.getTaskId());
        task.setFinalPlan(request.getFinalPlan());
        task.setTotalSteps(request.getTotalSteps() == null ? 0 : request.getTotalSteps());
        task.setTotalTokens(request.getTotalTokens() == null ? 0 : request.getTotalTokens());
        task.setStatus("completed");
        task.setCompletedTime(new Date());
        return planTaskRepository.save(task);
    }

    @Override
    public PlanTrace saveTrace(PlanTraceRequest request) {
        if (request == null) {
            throw new RuntimeException("请求不能为空");
        }
        return saveTrace(request.getTaskId(), request.getEvents());
    }

    @Override
    public PlanTrace saveTrace(String taskId, Object events) {
        getTask(taskId);
        PlanTrace trace = planTraceRepository.findFirstByTaskIdOrderByCreatedTimeDesc(taskId)
                .orElseGet(() -> {
                    PlanTrace created = new PlanTrace();
                    created.setTraceId(generateId("trace"));
                    created.setTaskId(taskId);
                    return created;
                });
        trace.setEvents(toJson(events));
        trace.setCreatedTime(new Date());
        return planTraceRepository.save(trace);
    }

    @Override
    public PlanTrace getTrace(String taskId) {
        getTask(taskId);
        return planTraceRepository.findFirstByTaskIdOrderByCreatedTimeDesc(taskId)
                .orElseThrow(() -> new RuntimeException("推理轨迹不存在"));
    }

    @Override
    public Map<String, Object> getHistory(Integer userId, int page, int size) {
        int fixedPage = Math.max(page, 1);
        int fixedSize = Math.max(size, 1);
        Pageable pageable = PageRequest.of(fixedPage - 1, fixedSize);
        Page<PlanTask> taskPage = planTaskRepository.findByUserIdOrderByCreatedTimeDesc(userId, pageable);

        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (PlanTask task : taskPage.getContent()) {
            Map<String, Object> item = new HashMap<String, Object>();
            item.put("taskId", task.getTaskId());
            item.put("sessionId", task.getSessionId());
            item.put("inputQuery", task.getInputQuery());
            item.put("status", task.getStatus());
            item.put("createdTime", task.getCreatedTime() == null ? null : task.getCreatedTime().getTime());
            item.put("totalTokens", task.getTotalTokens());
            list.add(item);
        }

        Map<String, Object> result = new HashMap<String, Object>();
        result.put("list", list);
        result.put("total", taskPage.getTotalElements());
        result.put("page", fixedPage);
        result.put("size", fixedSize);
        return result;
    }

    @Override
    public Map<String, Object> getHistoryDetail(Integer userId, String taskId) {
        PlanTask task = getTask(taskId);
        if (!task.getUserId().equals(userId)) {
            throw new RuntimeException("无权访问该任务");
        }

        PlanTrace trace = planTraceRepository.findFirstByTaskIdOrderByCreatedTimeDesc(taskId).orElse(null);
        JsonNode events = objectMapper.createArrayNode();
        if (trace != null && trace.getEvents() != null) {
            try {
                events = objectMapper.readTree(trace.getEvents());
            } catch (Exception ignored) {
                events = objectMapper.createArrayNode();
            }
        }

        Map<String, Object> result = new HashMap<String, Object>();
        result.put("task", task);
        result.put("trace", trace);
        result.put("events", events);
        return result;
    }

    private String generateId(String prefix) {
        String day = new SimpleDateFormat("yyyyMMdd").format(new Date());
        String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder suffix = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < 8; i++) {
            suffix.append(chars.charAt(random.nextInt(chars.length())));
        }
        return prefix + "_" + day + "_" + suffix;
    }

    private String toJson(Object value) {
        if (value == null) {
            return "[]";
        }
        if (value instanceof String) {
            return (String) value;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new RuntimeException("轨迹序列化失败");
        }
    }
}
