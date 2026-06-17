package com.example.travel_agent.config;

import com.example.travel_agent.po.Conversation;
import com.example.travel_agent.po.ExternalSourceConfig;
import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.repository.ConversationRepository;
import com.example.travel_agent.repository.ExternalSourceConfigRepository;
import com.example.travel_agent.repository.KnowledgeItemRepository;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.service.EmbeddingService;
import com.example.travel_agent.service.ToolConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ToolConfigService toolConfigService;
    private final PlanTaskRepository planTaskRepository;
    private final ConversationRepository conversationRepository;
    private final KnowledgeItemRepository knowledgeItemRepository;
    private final EmbeddingService embeddingService;
    private final ExternalSourceConfigRepository externalSourceConfigRepository;

    @Autowired
    public DataInitializer(ToolConfigService toolConfigService,
                           PlanTaskRepository planTaskRepository,
                           ConversationRepository conversationRepository,
                           KnowledgeItemRepository knowledgeItemRepository,
                           EmbeddingService embeddingService,
                           ExternalSourceConfigRepository externalSourceConfigRepository) {
        this.toolConfigService = toolConfigService;
        this.planTaskRepository = planTaskRepository;
        this.conversationRepository = conversationRepository;
        this.knowledgeItemRepository = knowledgeItemRepository;
        this.embeddingService = embeddingService;
        this.externalSourceConfigRepository = externalSourceConfigRepository;
    }

    @Override
    public void run(String... args) {
        try {
            toolConfigService.initBuiltinTools();
        } catch (Exception e) {
            // 初始化失败不阻塞启动
        }
        try {
            backfillConversations();
        } catch (Exception e) {
            // 回填失败不阻塞启动
        }
        try {
            backfillEmbeddings();
        } catch (Exception e) {
            // embedding回填失败不阻塞启动
        }
        try {
            backfillSourceType();
        } catch (Exception e) {
            // 回填失败不阻塞启动
        }
        try {
            seedDataSources();
        } catch (Exception e) {
            // 种子数据创建失败不阻塞启动
        }
    }

    private void backfillConversations() {
        List<PlanTask> allTasks = planTaskRepository.findAll();
        Set<String> seenSessions = new HashSet<>();
        for (PlanTask task : allTasks) {
            String sessionId = task.getSessionId();
            if (sessionId == null || sessionId.trim().isEmpty() || seenSessions.contains(sessionId)) {
                continue;
            }
            seenSessions.add(sessionId);
            if (conversationRepository.findBySessionId(sessionId).isPresent()) {
                continue;
            }
            Conversation conv = new Conversation();
            conv.setSessionId(sessionId);
            conv.setUserId(task.getUserId());
            // 用第一条输入作为名称
            String name = task.getInputQuery();
            if (name != null && name.length() > 50) {
                name = name.substring(0, 50) + "...";
            }
            conv.setName(name != null ? name : "历史对话");
            conversationRepository.save(conv);
        }
    }

    private void backfillEmbeddings() {
        List<KnowledgeItem> all = knowledgeItemRepository.findAll();
        embeddingService.warmCache(all);
        System.out.println("[DataInitializer] Embedding 缓存已预热，共 " + all.size() + " 条知识");
    }

    private void backfillSourceType() {
        List<KnowledgeItem> all = knowledgeItemRepository.findAll();
        int updated = 0;
        for (KnowledgeItem item : all) {
            boolean changed = false;
            if (item.getSourceType() == null) {
                if (item.getSourceSessionId() != null && !item.getSourceSessionId().isEmpty()) {
                    item.setSourceType("SESSION_EXTRACT");
                } else {
                    item.setSourceType("MANUAL");
                }
                changed = true;
            }
            if (item.getUpdatedAt() == null) {
                item.setUpdatedAt(item.getCreatedTime() != null ? item.getCreatedTime() : new Date());
                changed = true;
            }
            if (changed) {
                knowledgeItemRepository.save(item);
                updated++;
            }
        }
        if (updated > 0) {
            System.out.println("[DataInitializer] sourceType 回填完成，共更新 " + updated + " 条知识");
        }
    }

    private void seedDataSources() {
        if (externalSourceConfigRepository.count() > 0) return;

        ExternalSourceConfig baidu = new ExternalSourceConfig();
        baidu.setName("百度百科");
        baidu.setBaseUrl("https://baike.baidu.com/item/");
        baidu.setCrawlRule(".lemma-content, [class*=para]");
        baidu.setCronExpression("0 0 3 * * ?");
        baidu.setEnabled(true);
        baidu.setStatus("IDLE");
        externalSourceConfigRepository.save(baidu);

        System.out.println("[DataInitializer] 已创建默认数据源：百度百科");
    }
}
