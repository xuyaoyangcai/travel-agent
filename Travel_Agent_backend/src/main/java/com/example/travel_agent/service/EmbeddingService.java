package com.example.travel_agent.service;

import com.example.travel_agent.po.KnowledgeItem;

import java.util.List;
import java.util.Map;

public interface EmbeddingService {
    String generateEmbedding(String text);

    String generateEmbedding(String text, List<String> corpusTexts);

    double cosineSimilarity(String vecA, String vecB);

    Map<Integer, Double> parseVector(String serialized);

    String getOrComputeEmbedding(Long knowledgeId, String content);

    void warmCache(List<KnowledgeItem> items);
}
