package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.ConversationKnowledge;
import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.repository.ConversationKnowledgeRepository;
import com.example.travel_agent.repository.KnowledgeItemRepository;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.service.EmbeddingService;
import com.example.travel_agent.service.KnowledgeService;
import com.example.travel_agent.service.LlmPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class KnowledgeServiceImpl implements KnowledgeService {

    private final KnowledgeItemRepository knowledgeItemRepository;
    private final PlanTaskRepository planTaskRepository;
    private final ConversationKnowledgeRepository conversationKnowledgeRepository;
    private final LlmPlanService llmPlanService;
    private final EmbeddingService embeddingService;

    @Autowired
    public KnowledgeServiceImpl(KnowledgeItemRepository knowledgeItemRepository,
                                PlanTaskRepository planTaskRepository,
                                ConversationKnowledgeRepository conversationKnowledgeRepository,
                                LlmPlanService llmPlanService,
                                EmbeddingService embeddingService) {
        this.knowledgeItemRepository = knowledgeItemRepository;
        this.planTaskRepository = planTaskRepository;
        this.conversationKnowledgeRepository = conversationKnowledgeRepository;
        this.llmPlanService = llmPlanService;
        this.embeddingService = embeddingService;
    }

    @Override
    @Transactional
    public KnowledgeItem extractFromSession(String sessionId, Integer userId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        List<PlanTask> tasks = planTaskRepository.findBySessionIdAndUserIdOrderByCreatedTimeAsc(sessionId, userId);
        if (tasks.isEmpty()) {
            throw new RuntimeException("该会话下没有任务");
        }

        List<PlanTask> completedTasks = tasks.stream()
                .filter(t -> "completed".equals(t.getStatus()) && t.getFinalPlan() != null)
                .collect(Collectors.toList());
        if (completedTasks.isEmpty()) {
            throw new RuntimeException("该会话下没有已完成的规划任务");
        }

        StringBuilder summaryInput = new StringBuilder();
        summaryInput.append("请从以下旅行规划对话中提取关键知识，生成一条简洁的知识摘要。");
        summaryInput.append("包括：目的地城市、推荐景点、住宿建议、天气情况、行程天数、交通提示和其他有价值的旅行信息。");
        summaryInput.append("请用中文回答，控制在300字以内。\n\n");

        for (PlanTask task : completedTasks) {
            summaryInput.append("---\n用户需求：").append(task.getInputQuery()).append("\n");
            if (task.getFinalPlan() != null) {
                summaryInput.append("最终规划：").append(task.getFinalPlan()).append("\n");
            }
        }

        String title;
        String content;
        String category;
        try {
            String summary = llmPlanService.generateGeneralReply(summaryInput.toString());
            content = summary;

            // 从摘要中提取标题（第一句或前30字）
            int endIndex = Math.min(summary.length(), 80);
            String firstLine = summary.substring(0, endIndex);
            int newlineIdx = firstLine.indexOf('\n');
            if (newlineIdx > 0) {
                firstLine = firstLine.substring(0, newlineIdx);
            }
            title = firstLine.replaceAll("[#*\\-]", "").trim();
            if (title.length() > 50) {
                title = title.substring(0, 50) + "...";
            }

            // 尝试从需求中提取分类
            String query = completedTasks.get(0).getInputQuery();
            category = extractCategory(query);
        } catch (RuntimeException e) {
            // LLM调用失败时，使用原始内容
            PlanTask first = completedTasks.get(0);
            title = "旅行规划 - " + first.getInputQuery();
            if (title.length() > 80) title = title.substring(0, 80) + "...";
            content = first.getFinalPlan() != null ? first.getFinalPlan() : first.getInputQuery();
            category = extractCategory(first.getInputQuery());
        }

        KnowledgeItem item = new KnowledgeItem();
        item.setUserId(userId);
        item.setSourceSessionId(sessionId);
        item.setSourceType("SESSION_EXTRACT");
        item.setUpdatedAt(new Date());
        item.setSourceTaskId(completedTasks.get(0).getTaskId());
        item.setTitle(title);
        item.setContent(content);
        item.setCategory(category);
        item = knowledgeItemRepository.save(item);

        embeddingService.getOrComputeEmbedding(item.getId(), content);
        return item;
    }

    @Override
    public Map<String, Object> getUserKnowledge(Integer userId, int page, int size, String keyword, String sourceType) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        int fixedPage = Math.max(page, 1);
        int fixedSize = Math.max(size, 1);
        Pageable pageable = PageRequest.of(fixedPage - 1, fixedSize);

        Page<KnowledgeItem> itemPage;
        if (keyword != null && !keyword.trim().isEmpty()) {
            itemPage = knowledgeItemRepository.searchByUser(userId, keyword.trim(),
                    (sourceType != null && !sourceType.trim().isEmpty()) ? sourceType.trim() : null, pageable);
        } else if (sourceType != null && !sourceType.trim().isEmpty()) {
            if ("EXTERNAL_CRAWL".equals(sourceType.trim())) {
                // 外部爬取知识公开可见，不按 userId 过滤
                itemPage = knowledgeItemRepository.findByUserIdAndSourceType(userId, sourceType.trim(), pageable);
                List<KnowledgeItem> external = knowledgeItemRepository.findAllExternalCrawl();
                // 合并：如果当前用户没有爬取数据，也返回公开的
                if (itemPage.getTotalElements() == 0 && !external.isEmpty()) {
                    itemPage = new org.springframework.data.domain.PageImpl<>(external, pageable, external.size());
                }
            } else {
                itemPage = knowledgeItemRepository.findByUserIdAndSourceType(userId, sourceType.trim(), pageable);
            }
        } else {
            itemPage = knowledgeItemRepository.findByUserIdOrderByCreatedTimeDesc(userId, pageable);
            // 同时追加公开外部知识
            List<KnowledgeItem> external = knowledgeItemRepository.findAllExternalCrawl();
            if (!external.isEmpty()) {
                List<KnowledgeItem> combined = new ArrayList<>(itemPage.getContent());
                combined.addAll(external);
                combined.sort((a, b) -> {
                    Date d1 = a.getCreatedTime() != null ? a.getCreatedTime() : new Date(0);
                    Date d2 = b.getCreatedTime() != null ? b.getCreatedTime() : new Date(0);
                    return d2.compareTo(d1);
                });
                int start = (int) pageable.getOffset();
                int end = Math.min(start + pageable.getPageSize(), combined.size());
                if (start < combined.size()) {
                    itemPage = new org.springframework.data.domain.PageImpl<>(
                            combined.subList(start, end), pageable, combined.size());
                }
            }
        }

        List<Map<String, Object>> list = new ArrayList<>();
        for (KnowledgeItem item : itemPage.getContent()) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("id", item.getId());
            entry.put("title", item.getTitle());
            entry.put("category", item.getCategory());
            entry.put("content", item.getContent());
            entry.put("sourceSessionId", item.getSourceSessionId());
            entry.put("sourceUrl", item.getSourceUrl());
            entry.put("sourceTitle", item.getSourceTitle());
            entry.put("sourceType", item.getSourceType());
            entry.put("createdTime", item.getCreatedTime());
            entry.put("updatedAt", item.getUpdatedAt());
            list.add(entry);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", itemPage.getTotalElements());
        result.put("page", fixedPage);
        result.put("size", fixedSize);
        return result;
    }

    @Override
    public KnowledgeItem getKnowledge(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("知识ID不能为空");
        }
        KnowledgeItem item = knowledgeItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("知识条目不存在"));
        // 外部爬取知识公开可读
        if ("EXTERNAL_CRAWL".equals(item.getSourceType())) {
            return item;
        }
        if (item.getUserId() == null || !item.getUserId().equals(userId)) {
            throw new RuntimeException("无权访问该知识条目");
        }
        return item;
    }

    @Override
    @Transactional
    public void deleteKnowledge(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("知识ID不能为空");
        }
        KnowledgeItem item = knowledgeItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("知识条目不存在"));
        // 外部爬取知识只有所属用户可删除（公开知识的拥有者）
        if ("EXTERNAL_CRAWL".equals(item.getSourceType()) && !item.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除该知识条目");
        }
        if (!"EXTERNAL_CRAWL".equals(item.getSourceType()) && (item.getUserId() == null || !item.getUserId().equals(userId))) {
            throw new RuntimeException("无权删除该知识条目");
        }
        for (ConversationKnowledge ck : conversationKnowledgeRepository.findByKnowledgeId(id)) {
            conversationKnowledgeRepository.delete(ck);
        }
        knowledgeItemRepository.delete(item);
    }

    @Override
    @Transactional
    public void updateTitle(Long id, String title, Integer userId) {
        if (id == null) {
            throw new RuntimeException("知识ID不能为空");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new RuntimeException("标题不能为空");
        }
        KnowledgeItem item = getKnowledge(id, userId);
        item.setTitle(title.trim());
        knowledgeItemRepository.save(item);
    }

    @Override
    @Transactional
    public void shareToSession(Long knowledgeId, String sessionId, Integer userId) {
        if (knowledgeId == null) {
            throw new RuntimeException("知识ID不能为空");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        String sid = sessionId.trim();
        getKnowledge(knowledgeId, userId);

        for (ConversationKnowledge existing : conversationKnowledgeRepository.findByUserIdAndSessionId(userId, sid)) {
            if (knowledgeId.equals(existing.getKnowledgeId())) {
                return;
            }
        }

        ConversationKnowledge ck = new ConversationKnowledge();
        ck.setUserId(userId);
        ck.setSessionId(sid);
        ck.setKnowledgeId(knowledgeId);
        conversationKnowledgeRepository.save(ck);
    }

    @Override
    public List<Long> getSessionKnowledgeIds(String sessionId, Integer userId) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        List<Long> ids = new ArrayList<>();
        for (ConversationKnowledge ck : conversationKnowledgeRepository.findByUserIdAndSessionId(userId, sessionId.trim())) {
            ids.add(ck.getKnowledgeId());
        }
        return ids;
    }

    @Override
    @Transactional
    public List<Long> saveSessionKnowledgeIds(String sessionId, List<Long> knowledgeIds, Integer userId) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        String sid = sessionId.trim();

        Set<Long> validIds = new LinkedHashSet<>();
        if (knowledgeIds != null) {
            for (Long knowledgeId : knowledgeIds) {
                if (knowledgeId == null) {
                    continue;
                }
                getKnowledge(knowledgeId, userId);
                validIds.add(knowledgeId);
            }
        }

        List<ConversationKnowledge> existingRows = conversationKnowledgeRepository.findByUserIdAndSessionId(userId, sid);
        Set<Long> existingIds = new LinkedHashSet<>();
        for (ConversationKnowledge row : existingRows) {
            existingIds.add(row.getKnowledgeId());
            if (!validIds.contains(row.getKnowledgeId())) {
                conversationKnowledgeRepository.delete(row);
            }
        }

        for (Long knowledgeId : validIds) {
            if (existingIds.contains(knowledgeId)) {
                continue;
            }
            ConversationKnowledge ck = new ConversationKnowledge();
            ck.setUserId(userId);
            ck.setSessionId(sid);
            ck.setKnowledgeId(knowledgeId);
            conversationKnowledgeRepository.save(ck);
        }
        return new ArrayList<>(validIds);
    }

    @Override
    public List<KnowledgeItem> retrieveRelatedKnowledge(String query, Integer userId, int topK) {
        if (query == null || query.trim().isEmpty() || userId == null) {
            return new ArrayList<>();
        }
        // 合并用户私有知识 + 公开外部爬取知识
        List<KnowledgeItem> allItems = new ArrayList<>();
        allItems.addAll(knowledgeItemRepository.findAllByUserId(userId));
        allItems.addAll(knowledgeItemRepository.findAllExternalCrawl());

        if (allItems.isEmpty()) return new ArrayList<>();

        String queryVec = embeddingService.generateEmbedding(query);
        if (queryVec == null || queryVec.isEmpty()) return new ArrayList<>();

        List<Map.Entry<KnowledgeItem, Double>> scored = new ArrayList<>();
        for (KnowledgeItem item : allItems) {
            String itemVec = embeddingService.getOrComputeEmbedding(item.getId(), item.getContent());
            if (itemVec == null || itemVec.isEmpty()) continue;
            double score = embeddingService.cosineSimilarity(queryVec, itemVec);
            if (score > 0.0) {
                scored.add(new HashMap.SimpleEntry<>(item, score));
            }
        }

        scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        int limit = Math.min(topK, scored.size());
        List<KnowledgeItem> result = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            result.add(scored.get(i).getKey());
        }
        return result;
    }

    @Override
    @Transactional
    public KnowledgeItem createKnowledge(Integer userId, String title, String content, String category) {
        if (userId == null) throw new RuntimeException("用户ID不能为空");
        if (title == null || title.trim().isEmpty()) throw new RuntimeException("标题不能为空");
        if (content == null || content.trim().isEmpty()) throw new RuntimeException("内容不能为空");

        KnowledgeItem item = new KnowledgeItem();
        item.setUserId(userId);
        item.setTitle(title.trim());
        item.setContent(content.trim());
        item.setCategory(category != null ? category.trim() : "综合");
        item.setSourceType("MANUAL");
        item.setUpdatedAt(new Date());
        item = knowledgeItemRepository.save(item);
        embeddingService.getOrComputeEmbedding(item.getId(), content);
        return item;
    }

    private String extractCategory(String query) {
        if (query == null) return "综合";
        if (query.contains("景点") || query.contains("游玩") || query.contains("看")) return "景点";
        if (query.contains("酒店") || query.contains("住宿") || query.contains("住")) return "住宿";
        if (query.contains("天气")) return "天气";
        if (query.contains("美食") || query.contains("吃") || query.contains("小吃")) return "美食";
        if (query.contains("交通") || query.contains("出行")) return "交通";
        return "综合";
    }
}
