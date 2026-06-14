package com.example.travel_agent.service.react;

import com.example.travel_agent.service.LlmPlanService;
import com.example.travel_agent.service.TravelToolService;
import com.example.travel_agent.service.tool.ToolRegistry;
import com.example.travel_agent.service.tool.ToolMetadata;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ReAct 循环控制器
 * 管理 Thought → Action → Observation → Thought 多轮推理循环
 */
@Component
public class ReActLoop {

    private final ToolRegistry toolRegistry;
    private final TravelToolService travelToolService;
    private final LlmPlanService llmPlanService;
    private final ReActOutputParser outputParser;
    private final ObjectMapper objectMapper;

    // 默认配置
    private static final int DEFAULT_MAX_STEPS = 10;
    private static final int DEFAULT_MAX_FAILURES = 3;

    @Autowired
    public ReActLoop(ToolRegistry toolRegistry,
                     TravelToolService travelToolService,
                     LlmPlanService llmPlanService,
                     ReActOutputParser outputParser,
                     ObjectMapper objectMapper) {
        this.toolRegistry = toolRegistry;
        this.travelToolService = travelToolService;
        this.llmPlanService = llmPlanService;
        this.outputParser = outputParser;
        this.objectMapper = objectMapper;
    }

    /**
     * ReAct 循环结果
     */
    public static class ReActResult {
        private final boolean success;
        private final String finalAnswer;
        private final List<ReActStep> steps;
        private final int totalSteps;
        private final int totalTokens;
        private final String errorMessage;

        public ReActResult(boolean success, String finalAnswer, List<ReActStep> steps,
                           int totalSteps, int totalTokens, String errorMessage) {
            this.success = success;
            this.finalAnswer = finalAnswer;
            this.steps = steps;
            this.totalSteps = totalSteps;
            this.totalTokens = totalTokens;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getFinalAnswer() {
            return finalAnswer;
        }

        public List<ReActStep> getSteps() {
            return steps;
        }

        public int getTotalSteps() {
            return totalSteps;
        }

        public int getTotalTokens() {
            return totalTokens;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }

    /**
     * 运行 ReAct 循环
     * @param prompt 完整的提示词（包含系统提示、对话历史、工具描述、用户问题）
     * @param modelName 模型名称，可为 null 使用默认
     * @param userId 用户ID，用于工具权限检查
     * @return ReActResult
     */
    public ReActResult run(String prompt, String modelName, Integer userId) {
        return run(prompt, modelName, userId, DEFAULT_MAX_STEPS, null);
    }

    /**
     * 运行 ReAct 循环，并通过 SSE 推送每一步事件
     * @param prompt 完整提示词
     * @param modelName 模型名称
     * @param userId 用户ID
     * @param emitter SSE 推送器，可为 null 不推送
     * @return ReActResult
     */
    public ReActResult run(String prompt, String modelName, Integer userId, SseEmitter emitter) {
        return run(prompt, modelName, userId, DEFAULT_MAX_STEPS, emitter);
    }

    /**
     * 运行 ReAct 循环，指定最大步数
     */
    public ReActResult run(String prompt, String modelName, Integer userId, int maxSteps, SseEmitter emitter) {
        List<ReActStep> steps = new ArrayList<>();
        int failureCount = 0;
        int maxFailures = DEFAULT_MAX_FAILURES;
        int totalTokens = 0;

        String currentPrompt = prompt + "\n\n";

        for (int step = 1; step <= maxSteps; step++) {
            try {
                // 调用 LLM
                String llmOutput = llmPlanService.generateWithTools(currentPrompt, modelName);
                totalTokens += estimateTokens(prompt) + estimateTokens(llmOutput);

                // 解析输出
                ReActStep parsedStep = outputParser.parse(llmOutput, step);
                steps.add(parsedStep);

                // 推送事件到 SSE
                sendStepEvent(emitter, parsedStep);

                // 如果是最终答案，结束循环
                if (parsedStep.isFinal()) {
                    return new ReActResult(
                            true,
                            parsedStep.getFinalAnswer(),
                            steps,
                            step,
                            totalTokens,
                            null
                    );
                }

                // 如果需要调用工具
                if (parsedStep.hasAction()) {
                    // 执行工具
                    Object observation = executeTool(parsedStep.getActionName(), parsedStep.getActionInput(), userId);

                    // 创建 observation 步骤
                    ReActStep obsStep = ReActStep.builder()
                            .stepType(ReActStep.StepType.OBSERVATION)
                            .observation(observation)
                            .stepNumber(step)
                            .build();
                    steps.add(obsStep);
                    sendStepEvent(emitter, obsStep);

                    // 构建下一轮提示
                    currentPrompt = buildNextPrompt(currentPrompt, llmOutput, observation);
                } else {
                    // 只有 thought，继续下一轮
                    currentPrompt = buildNextPrompt(currentPrompt, llmOutput, null);
                }

            } catch (Exception e) {
                failureCount++;
                steps.add(ReActStep.builder()
                        .stepType(ReActStep.StepType.OBSERVATION)
                        .observation("Error: " + e.getMessage())
                        .stepNumber(step)
                        .build());
                if (failureCount >= maxFailures) {
                    return new ReActResult(
                            false,
                            null,
                            steps,
                            step,
                            totalTokens,
                            "连续失败达到上限: " + e.getMessage()
                    );
                }
                // 继续尝试
                currentPrompt += "\nError: " + e.getMessage() + "\n请重新尝试，修正格式。\n";
            }
        }

        // 超过最大步数，返回已收集的信息作为答案
        if (!steps.isEmpty() && steps.get(steps.size() - 1).isFinal()) {
            return new ReActResult(
                    true,
                    steps.get(steps.size() - 1).getFinalAnswer(),
                    steps,
                    maxSteps,
                    totalTokens,
                    null
            );
        }

        // 强制生成最终答案
        String forcedAnswer = forceGenerateFinalAnswer(currentPrompt, modelName, totalTokens);
        return new ReActResult(
                true,
                forcedAnswer,
                steps,
                maxSteps,
                totalTokens + estimateTokens(forcedAnswer),
                null
        );
    }

    /**
     * 执行工具调用
     */
    private Object executeTool(String actionName, Map<String, Object> actionInput, Integer userId) {
        if (actionName == null || actionName.trim().isEmpty()) {
            throw new RuntimeException("工具名称不能为空");
        }
        // handle special action
        String normalized = actionName.trim().toLowerCase();
        if ("finish".equals(normalized) || "final_answer".equals(normalized)) {
            return "FINISH";
        }
        return travelToolService.callTool(normalized, actionInput, userId);
    }

    /**
     * 构建下一轮提示词
     */
    private String buildNextPrompt(String currentPrompt, String llmOutput, Object observation) {
        StringBuilder sb = new StringBuilder(currentPrompt);
        sb.append(llmOutput);
        sb.append("\n\n");
        if (observation != null) {
            sb.append("Observation: ");
            sb.append(String.valueOf(observation));
            sb.append("\n\n");
            sb.append("Next thought:\n");
        }
        return sb.toString();
    }

    /**
     * 发送步骤事件到 SSE
     */
    private void sendStepEvent(SseEmitter emitter, ReActStep step) {
        if (emitter == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("stepNumber", step.getStepNumber());
        data.put("stepType", step.getStepType().name());
        data.put("thought", step.getThought());
        data.put("actionName", step.getActionName());
        data.put("actionInput", step.getActionInput());
        data.put("observation", step.getObservation());
        data.put("finalAnswer", step.getFinalAnswer());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "react_step");
        payload.put("data", data);

        try {
            emitter.send(SseEmitter.event().name("react_step").data(payload));
        } catch (IOException ignored) {
            // 连接关闭，忽略
        }
    }

    /**
     * 超过最大步数时强制生成最终答案
     */
    private String forceGenerateFinalAnswer(String currentPrompt, String modelName, int totalTokens) {
        String forcedPrompt = currentPrompt + "\n\n" +
                "你已经达到最大思考步数限制。请根据已收集到的所有工具返回结果，生成最终的旅行规划。\n" +
                "最终答案：\n";
        return llmPlanService.generateWithTools(forcedPrompt, modelName);
    }

    /**
     * 简单估计 token 数量
     */
    private int estimateTokens(String text) {
        if (text == null) {
            return 0;
        }
        // 简单估计：中文每个字约 1 token，英文每 4 字符约 1 token
        int chineseCount = 0;
        for (char c : text.toCharArray()) {
            if (c >= 0x4e00 && c <= 0x9fff) {
                chineseCount++;
            }
        }
        int otherCount = text.length() - chineseCount;
        return chineseCount + (otherCount + 3) / 4;
    }

    /**
     * 获取工具描述JSON，构建到system prompt中
     */
    public String getToolsJsonDescription() {
        List<ToolMetadata> tools = toolRegistry.listEnabledTools();
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(tools);
        } catch (Exception e) {
            return "[]";
        }
    }

    /**
     * 获取工具列表的markdown描述，给LLM阅读
     */
    public String getToolsMarkdownDescription() {
        List<ToolMetadata> tools = toolRegistry.listEnabledTools();
        StringBuilder sb = new StringBuilder();
        sb.append("可用工具列表:\n\n");
        for (ToolMetadata tool : tools) {
            sb.append("- **").append(tool.getName()).append("**: ").append(tool.getDescription()).append("\n");
            sb.append("  参数JSON Schema:\n");
            sb.append("  ```json\n");
            try {
                sb.append(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(tool.getParameters()));
            } catch (Exception e) {
                sb.append(tool.getParameters());
            }
            sb.append("\n  ```\n\n");
        }
        return sb.toString();
    }
}
