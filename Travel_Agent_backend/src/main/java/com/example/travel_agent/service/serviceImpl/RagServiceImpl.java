package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.repository.KnowledgeItemRepository;
import com.example.travel_agent.service.EmbeddingService;
import com.example.travel_agent.service.RagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RagServiceImpl implements RagService {

    private final KnowledgeItemRepository knowledgeItemRepository;
    private final EmbeddingService embeddingService;

    @Autowired
    public RagServiceImpl(KnowledgeItemRepository knowledgeItemRepository,
                          EmbeddingService embeddingService) {
        this.knowledgeItemRepository = knowledgeItemRepository;
        this.embeddingService = embeddingService;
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

        List<String> corpusContents = allItems.stream()
                .map(k -> k.getContent() != null ? k.getContent() : "")
                .collect(Collectors.toList());

        String queryVec = embeddingService.generateEmbedding(query, corpusContents);
        if (queryVec.isEmpty()) return new ArrayList<>();

        List<Map.Entry<KnowledgeItem, Double>> scored = new ArrayList<>();
        for (KnowledgeItem item : allItems) {
            String itemVec = embeddingService.getOrComputeEmbedding(item.getId(), item.getContent());
            if (itemVec == null || itemVec.isEmpty()) continue;
            double score = embeddingService.cosineSimilarity(queryVec, itemVec);
            if (score > 0.0) {
                scored.add(new AbstractMap.SimpleEntry<>(item, score));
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
    public String buildRagPrompt(List<KnowledgeItem> items) {
        if (items == null || items.isEmpty()) return null;

        StringBuilder sb = new StringBuilder();
        sb.append("\n## 参考知识\n");
        sb.append("以下知识条目与当前问题语义相关，按相似度从高到低排列：\n\n");

        int idx = 1;
        for (KnowledgeItem item : items) {
            sb.append("[").append(idx).append("] ");
            sb.append("标题：").append(item.getTitle()).append("\n");

            // 来源信息
            String sourceLabel = buildSourceLabel(item);
            if (!sourceLabel.isEmpty()) {
                sb.append("    来源：").append(sourceLabel);
            }
            if (item.getUpdatedAt() != null) {
                sb.append("    更新时间：").append(new SimpleDateFormat("yyyy-MM-dd").format(item.getUpdatedAt()));
            }
            sb.append("\n");
            sb.append("    内容：").append(item.getContent()).append("\n\n");
            idx++;
        }

        sb.append("使用规则：\n");
        sb.append("- 如果本次目的地和知识中的目的地不同，只继承用户偏好、避开项、节奏和旅行风格，不要照搬知识中的具体景点、酒店或天气。\n");
        sb.append("- 如果当前用户没有重新声明偏好，必须主动沿用知识中的可复用偏好，并在规划开头说明「已参考你的历史偏好」。\n");
        sb.append("- 在回答中使用参考知识时，必须在对应位置标注来源编号，如 [1]、[2]。\n");
        sb.append("- 回答末尾必须列出实际引用的来源列表，格式为：\n");
        sb.append("  **参考来源：**\n");
        sb.append("  - [1] 标题 - 来源名称 ([链接](URL))\n");
        sb.append("- 如果回答没有用到任何参考知识，不需要强行引用，也不需要列出参考来源。\n");
        return sb.toString();
    }

    private String buildSourceLabel(KnowledgeItem item) {
        String type = item.getSourceType();
        if ("EXTERNAL_CRAWL".equals(type)) {
            String url = item.getSourceUrl();
            String title = item.getSourceTitle();
            if (url != null && !url.isEmpty() && title != null && !title.isEmpty()) {
                return title + " (" + url + ")";
            } else if (url != null && !url.isEmpty()) {
                return url;
            }
            return title != null ? title : "";
        } else if ("SESSION_EXTRACT".equals(type)) {
            return "会话提取";
        } else {
            return "手动录入";
        }
    }
}
