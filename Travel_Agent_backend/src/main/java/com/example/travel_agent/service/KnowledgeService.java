package com.example.travel_agent.service;

import com.example.travel_agent.po.KnowledgeItem;

import java.util.List;
import java.util.Map;

public interface KnowledgeService {
    KnowledgeItem extractFromSession(String sessionId, Integer userId);

    Map<String, Object> getUserKnowledge(Integer userId, int page, int size, String keyword, String sourceType);

    KnowledgeItem getKnowledge(Long id, Integer userId);

    void deleteKnowledge(Long id, Integer userId);

    void updateTitle(Long id, String title, Integer userId);

    void shareToSession(Long knowledgeId, String sessionId, Integer userId);

    List<Long> getSessionKnowledgeIds(String sessionId, Integer userId);

    List<Long> saveSessionKnowledgeIds(String sessionId, List<Long> knowledgeIds, Integer userId);

    List<KnowledgeItem> retrieveRelatedKnowledge(String query, Integer userId, int topK);

    KnowledgeItem createKnowledge(Integer userId, String title, String content, String category);
}
