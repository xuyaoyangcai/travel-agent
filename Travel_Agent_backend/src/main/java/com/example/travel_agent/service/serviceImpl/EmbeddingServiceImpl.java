package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.service.EmbeddingService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class EmbeddingServiceImpl implements EmbeddingService {

    private static final int MAX_FEATURES = 80;
    private final ConcurrentHashMap<Long, String> embeddingCache = new ConcurrentHashMap<>();

    @Override
    public String generateEmbedding(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }
        Map<String, Integer> tf = countBiGrams(text);
        if (tf.isEmpty()) return "";

        double totalTerms = tf.values().stream().mapToInt(Integer::intValue).sum();
        Map<Integer, Double> tfidf = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : tf.entrySet()) {
            int hash = entry.getKey().hashCode() & 0x7FFFFFFF;
            double weight = entry.getValue() / totalTerms;
            tfidf.put(hash, weight);
        }

        return serializeSorted(tfidf, MAX_FEATURES);
    }

    @Override
    public String generateEmbedding(String text, List<String> corpusTexts) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }
        Map<String, Integer> tf = countBiGrams(text);
        if (tf.isEmpty()) return "";

        double totalTerms = tf.values().stream().mapToInt(Integer::intValue).sum();

        Map<String, Double> idf = computeIdf(corpusTexts);

        Map<Integer, Double> tfidf = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : tf.entrySet()) {
            String bg = entry.getKey();
            int hash = bg.hashCode() & 0x7FFFFFFF;
            double tfVal = entry.getValue() / totalTerms;
            double idfVal = idf.getOrDefault(bg, 1.0);
            tfidf.put(hash, tfVal * idfVal);
        }

        return serializeSorted(tfidf, MAX_FEATURES);
    }

    @Override
    public double cosineSimilarity(String vecA, String vecB) {
        Map<Integer, Double> mapA = parseVector(vecA);
        Map<Integer, Double> mapB = parseVector(vecB);
        if (mapA.isEmpty() || mapB.isEmpty()) return 0.0;

        double dot = 0.0;
        for (Map.Entry<Integer, Double> entry : mapA.entrySet()) {
            Double bVal = mapB.get(entry.getKey());
            if (bVal != null) {
                dot += entry.getValue() * bVal;
            }
        }

        double normA = 0.0;
        for (double v : mapA.values()) normA += v * v;
        double normB = 0.0;
        for (double v : mapB.values()) normB += v * v;

        if (normA == 0.0 || normB == 0.0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    @Override
    public Map<Integer, Double> parseVector(String serialized) {
        Map<Integer, Double> result = new LinkedHashMap<>();
        if (serialized == null || serialized.trim().isEmpty()) return result;
        for (String part : serialized.split(",")) {
            String[] kv = part.split(":");
            if (kv.length == 2) {
                try {
                    result.put(Integer.parseInt(kv[0]), Double.parseDouble(kv[1]));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return result;
    }

    private List<String> extractBiGrams(String text) {
        List<String> bigrams = new ArrayList<>();
        if (text == null || text.length() < 2) return bigrams;
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetterOrDigit(c) || Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN) {
                cleaned.append(c);
            } else if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                if (cleaned.length() > 0 && cleaned.charAt(cleaned.length() - 1) != ' ') {
                    cleaned.append(' ');
                }
            }
        }
        String filtered = cleaned.toString().replaceAll("\\s+", "");
        for (int i = 0; i < filtered.length() - 1; i++) {
            bigrams.add(filtered.substring(i, i + 2));
        }
        return bigrams;
    }

    private Map<String, Integer> countBiGrams(String text) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String bg : extractBiGrams(text)) {
            counts.put(bg, counts.getOrDefault(bg, 0) + 1);
        }
        return counts;
    }

    private Map<String, Double> computeIdf(List<String> corpusTexts) {
        int totalDocs = corpusTexts.size();
        Map<String, Integer> docFreq = new HashMap<>();
        for (String doc : corpusTexts) {
            Map<String, Integer> termSet = countBiGrams(doc);
            for (String bg : termSet.keySet()) {
                docFreq.put(bg, docFreq.getOrDefault(bg, 0) + 1);
            }
        }
        Map<String, Double> idf = new HashMap<>();
        for (Map.Entry<String, Integer> entry : docFreq.entrySet()) {
            idf.put(entry.getKey(), Math.log(1.0 + totalDocs / (1.0 + entry.getValue())));
        }
        return idf;
    }

    public String getOrComputeEmbedding(Long knowledgeId, String content) {
        String cached = embeddingCache.get(knowledgeId);
        if (cached != null) return cached;
        if (content == null || content.isEmpty()) return "";
        String emb = generateEmbedding(content);
        embeddingCache.put(knowledgeId, emb);
        return emb;
    }

    public void warmCache(List<com.example.travel_agent.po.KnowledgeItem> items) {
        for (com.example.travel_agent.po.KnowledgeItem item : items) {
            if (item.getContent() != null && !item.getContent().isEmpty()) {
                String emb = embeddingCache.get(item.getId());
                if (emb == null) {
                    emb = generateEmbedding(item.getContent());
                    embeddingCache.put(item.getId(), emb);
                }
            }
        }
    }

    public void invalidateCache(Long knowledgeId) {
        embeddingCache.remove(knowledgeId);
    }

    private String serializeSorted(Map<Integer, Double> tfidf, int topK) {
        return tfidf.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(topK)
                .map(e -> e.getKey() + ":" + String.format("%.6f", e.getValue()))
                .collect(Collectors.joining(","));
    }
}
