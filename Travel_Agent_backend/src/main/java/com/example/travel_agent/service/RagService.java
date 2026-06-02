package com.example.travel_agent.service;

import com.example.travel_agent.po.KnowledgeItem;

import java.util.List;

public interface RagService {
    List<KnowledgeItem> retrieveRelatedKnowledge(String query, Integer userId, int topK);

    String buildRagPrompt(List<KnowledgeItem> items);
}
