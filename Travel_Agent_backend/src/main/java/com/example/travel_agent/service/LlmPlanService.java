package com.example.travel_agent.service;

public interface LlmPlanService {
    String generateGeneralReply(String query);

    /**
     * @param model 可选模型名，为 null 时使用默认配置
     */
    String generateGeneralReply(String query, String model);

    /**
     * @param model 可选模型名
     * @param extraSystemPrompt 额外注入到 system prompt 的内容（会话历史等）
     */
    String generateGeneralReply(String query, String model, String extraSystemPrompt);

    String parseTravelIntent(String query);

    /**
     * @param model 可选模型名，为 null 时使用默认配置
     */
    String parseTravelIntent(String query, String model);

    /**
     * @param model 可选模型名
     * @param extraSystemPrompt 额外注入到需求解析阶段的上下文，例如跨会话知识中的用户偏好
     */
    String parseTravelIntent(String query, String model, String extraSystemPrompt);

    String generateTravelPlan(String query,
                              String city,
                              int days,
                              Object attractionResult,
                              Object hotelResult,
                              Object weatherResult);

    String generateTravelPlan(String query,
                              String city,
                              int days,
                              Object intent,
                              Object attractionResult,
                              Object hotelResult,
                              Object weatherResult);

    /**
     * @param model 可选模型名，为 null 时使用默认配置
     */
    String generateTravelPlan(String query,
                              String city,
                              int days,
                              Object attractionResult,
                              Object hotelResult,
                              Object weatherResult,
                              String model);

    /**
     * @param model 可选模型名，为 null 时使用默认配置
     */
    String generateTravelPlan(String query,
                              String city,
                              int days,
                              Object intent,
                              Object attractionResult,
                              Object hotelResult,
                              Object weatherResult,
                              String model);

    /**
     * @param model 可选模型名
     * @param extraSystemPrompt 额外注入到 system prompt 的内容（skill 指令、知识库等）
     */
    String generateTravelPlan(String query,
                              String city,
                              int days,
                              Object intent,
                              Object attractionResult,
                              Object hotelResult,
                              Object weatherResult,
                              String model,
                              String extraSystemPrompt);

    /**
     * 直接使用完整提示词调用LLM，用于ReAct循环
     * @param fullPrompt 完整的提示词，包含Thought/Action格式说明和工具描述
     * @param model 模型名称
     * @return LLM生成的文本输出
     */
    String generateWithTools(String fullPrompt, String model);
}
