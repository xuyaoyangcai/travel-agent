package com.example.travel_agent.service;

import java.util.Map;

public interface RagasService {
    /**
     * 评估单条规划结果
     *
     * @param inputQuery          用户原始输入
     * @param outputPlan          Agent 输出的规划
     * @param expectedDestination 预期目的地（可为 null）
     * @param expectedDays        预期天数（可为 null）
     * @return Map 包含 faithfulness(Float), relevancy(Float), feedback(String)
     */
    Map<String, Object> evaluate(String inputQuery, String outputPlan,
                                  String expectedDestination, Integer expectedDays);
}
