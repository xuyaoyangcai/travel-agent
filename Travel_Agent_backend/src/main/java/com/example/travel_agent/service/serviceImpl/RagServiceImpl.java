package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.repository.KnowledgeItemRepository;
import com.example.travel_agent.service.EmbeddingService;
import com.example.travel_agent.service.RagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
        List<KnowledgeItem> allItems = knowledgeItemRepository.findAllByUserId(userId);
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
        sb.append("\n## 语义检索知识（基于相关性自动召回）\n");
        sb.append("以下知识条目与当前问题语义相关，按相似度从高到低排列，优先参考其中的用户偏好、避开项和旅行风格：\n");

        int idx = 1;
        for (KnowledgeItem item : items) {
            sb.append("\n[知识来源").append(idx).append("：").append(item.getTitle()).append("]\n");
            sb.append(item.getContent()).append("\n");
            idx++;
        }

        sb.append("\n使用规则：\n");
        sb.append("- 如果本次目的地和知识中的目的地不同，只继承用户偏好、避开项、节奏和旅行风格，不要照搬知识中的具体景点、酒店或天气。\n");
        sb.append("- 如果当前用户没有重新声明偏好，必须主动沿用知识中的可复用偏好，并在规划开头说明「已参考你的历史偏好」。\n");
        sb.append("- 在规划中引用知识来源时，标注「参考知识：{标题}」。\n");
        return sb.toString();
    }
}
