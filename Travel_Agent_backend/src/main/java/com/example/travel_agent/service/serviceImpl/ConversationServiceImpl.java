package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.Conversation;
import com.example.travel_agent.po.PlanTask;

import com.example.travel_agent.repository.ConversationRepository;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.repository.PlanTraceRepository;
import com.example.travel_agent.service.ConversationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ConversationServiceImpl implements ConversationService {

    private final ConversationRepository conversationRepository;
    private final PlanTaskRepository planTaskRepository;
    private final PlanTraceRepository planTraceRepository;

    @Autowired
    public ConversationServiceImpl(ConversationRepository conversationRepository,
                                   PlanTaskRepository planTaskRepository,
                                   PlanTraceRepository planTraceRepository) {
        this.conversationRepository = conversationRepository;
        this.planTaskRepository = planTaskRepository;
        this.planTraceRepository = planTraceRepository;
    }

    @Override
    @Transactional
    public Conversation getOrCreateConversation(Integer userId, String sessionId, String name) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        Optional<Conversation> existing = conversationRepository.findBySessionId(sessionId);
        if (existing.isPresent()) {
            Conversation conv = existing.get();
            // 会话名称只在创建时自动取首轮输入，后续消息只刷新更新时间，避免覆盖用户手动重命名。
            conv.setUpdatedTime(new Date());
            return conversationRepository.save(conv);
        }
        Conversation conv = new Conversation();
        conv.setSessionId(sessionId);
        conv.setUserId(userId);
        conv.setName(name != null && !name.trim().isEmpty() ? name : "新对话");
        return conversationRepository.save(conv);
    }

    @Override
    @Transactional
    public Map<String, Object> getUserConversations(Integer userId, int page, int size, String keyword) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        // 自动同步：将 plan_tasks 中存在但 conversations 中缺失的 session 补建
        syncConversationsFromPlanTasks(userId);

        int fixedPage = Math.max(page, 1);
        int fixedSize = Math.max(size, 1);
        Pageable pageable = PageRequest.of(fixedPage - 1, fixedSize);

        Page<Conversation> convPage;
        if (keyword != null && !keyword.trim().isEmpty()) {
            convPage = conversationRepository.searchByUser(userId, keyword.trim(), pageable);
        } else {
            convPage = conversationRepository.findByUserIdOrderByUpdatedTimeDesc(userId, pageable);
        }

        List<Map<String, Object>> list = new ArrayList<>();
        for (Conversation conv : convPage.getContent()) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", conv.getId());
            item.put("sessionId", conv.getSessionId());
            item.put("name", conv.getName());
            item.put("createdTime", conv.getCreatedTime());
            item.put("updatedTime", conv.getUpdatedTime());
            list.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", convPage.getTotalElements());
        result.put("page", fixedPage);
        result.put("size", fixedSize);
        return result;
    }

    @Override
    public Map<String, Object> getConversationDetail(String sessionId, Integer userId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        Conversation conv = conversationRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) {
            throw new RuntimeException("无权访问该会话");
        }

        List<PlanTask> tasks = planTaskRepository.findBySessionIdAndUserIdOrderByCreatedTimeAsc(sessionId, userId);
        List<Map<String, Object>> taskList = new ArrayList<>();
        for (PlanTask task : tasks) {
            Map<String, Object> item = new HashMap<>();
            item.put("taskId", task.getTaskId());
            item.put("inputQuery", task.getInputQuery());
            item.put("status", task.getStatus());
            item.put("createdTime", task.getCreatedTime());
            item.put("totalTokens", task.getTotalTokens());
            taskList.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("conversation", conv);
        result.put("tasks", taskList);
        return result;
    }

    @Override
    @Transactional
    public Conversation renameConversation(String sessionId, Integer userId, String newName) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        if (newName == null || newName.trim().isEmpty()) {
            throw new RuntimeException("会话名称不能为空");
        }
        Conversation conv = conversationRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) {
            throw new RuntimeException("无权修改该会话");
        }
        conv.setName(newName.trim());
        conv.setUpdatedTime(new Date());
        return conversationRepository.save(conv);
    }

    private void syncConversationsFromPlanTasks(Integer userId) {
        List<String> existingSessions = conversationRepository.findSessionIdsByUserId(userId);
        List<PlanTask> userTasks = planTaskRepository.findByUserIdOrderByCreatedTimeDesc(userId);
        Set<String> seen = new HashSet<>(existingSessions);
        for (PlanTask task : userTasks) {
            String sid = task.getSessionId();
            if (sid == null || sid.trim().isEmpty() || seen.contains(sid)) {
                continue;
            }
            seen.add(sid);
            String name = task.getInputQuery();
            if (name != null && name.length() > 50) {
                name = name.substring(0, 50) + "...";
            }
            Conversation conv = new Conversation();
            conv.setSessionId(sid);
            conv.setUserId(userId);
            conv.setName(name != null ? name : "历史对话");
            conversationRepository.save(conv);
        }
    }

    @Override
    @Transactional
    public void deleteConversation(String sessionId, Integer userId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        Conversation conv = conversationRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除该会话");
        }

        // 级联删除任务和轨迹
        List<PlanTask> tasks = planTaskRepository.findBySessionIdOrderByCreatedTimeAsc(sessionId);
        for (PlanTask task : tasks) {
            planTraceRepository.deleteByTaskId(task.getTaskId());
            planTaskRepository.delete(task);
        }
        conversationRepository.deleteBySessionId(sessionId);
    }
}
