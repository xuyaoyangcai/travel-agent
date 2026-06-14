package com.example.travel_agent.service.react;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ReAct 输出解析器
 * 从 LLM 输出中提取 Thought、Action、ActionInput
 * 支持两种格式：
 * 1. JSON 格式：{"thought": "...", "action": "...", "action_input": {...}}
 * 2. 标签格式：Thought: ...\nAction: ...\nAction Input: ...
 * 3. 最终答案：{"final_answer": "..."} 或 Final Answer: ...
 */
@Component
public class ReActOutputParser {

    private final ObjectMapper objectMapper;

    // 正则模式匹配标签格式
    private static final Pattern THOUGHT_PATTERN = Pattern.compile(
            "Thought:\\s*(.*?)(?=\\n(?:Action:|Action Input:|Final Answer:)|$)",
            Pattern.DOTALL
    );
    private static final Pattern ACTION_PATTERN = Pattern.compile(
            "Action:\\s*(.*?)(?=\\n(?:Action Input:|Final Answer:|$))",
            Pattern.DOTALL
    );
    private static final Pattern ACTION_INPUT_PATTERN = Pattern.compile(
            "Action Input:\\s*(.*?)(?=\\n(?:Thought:|Action:|Observation:|Final Answer:)|$)",
            Pattern.DOTALL
    );
    private static final Pattern FINAL_ANSWER_PATTERN = Pattern.compile(
            "Final Answer:\\s*(.*)$",
            Pattern.DOTALL
    );
    private static final Pattern FINAL_ANSWER_JSON_PATTERN = Pattern.compile(
            "\"final_answer\"\\s*:\\s*\"(.*?)\"",
            Pattern.DOTALL
    );

    public ReActOutputParser() {
        this.objectMapper = new ObjectMapper();
    }

    public ReActOutputParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 解析 LLM 输出，返回 ReActStep
     */
    public ReActStep parse(String text, int stepNumber) {
        if (text == null || text.trim().isEmpty()) {
            throw new RuntimeException("解析失败：输出为空");
        }

        String cleanText = cleanOutput(text);

        // 优先尝试解析 JSON
        ReActStep jsonResult = tryParseJson(cleanText, stepNumber);
        if (jsonResult != null) {
            return jsonResult;
        }

        // 尝试解析标签格式
        return parseTagFormat(cleanText, stepNumber);
    }

    /**
     * 清理输出：移除代码块标记，trim
     */
    private String cleanOutput(String text) {
        String result = text.trim();
        // 移除 ```json 和 ``` 标记
        if (result.startsWith("```")) {
            result = result.replaceFirst("^```(?:json)?\\s*", "");
            result = result.replaceFirst("\\s*```$", "");
        }
        return result.trim();
    }

    /**
     * 尝试解析 JSON 格式
     */
    private ReActStep tryParseJson(String text, int stepNumber) {
        try {
            JsonNode node = objectMapper.readTree(text);

            // 最终答案
            if (node.has("final_answer") || node.has("finalAnswer")) {
                String finalAnswer = node.has("final_answer")
                        ? node.get("final_answer").asText()
                        : node.get("finalAnswer").asText();
                String thought = node.has("thought") ? node.get("thought").asText() : null;
                return ReActStep.builder()
                        .stepType(ReActStep.StepType.FINAL_ANSWER)
                        .thought(thought)
                        .finalAnswer(finalAnswer)
                        .stepNumber(stepNumber)
                        .build();
            }

            // action
            if (node.has("action") || node.has("thought")) {
                String thought = node.has("thought") ? node.get("thought").asText() : null;
                String action = node.has("action") ? node.get("action").asText() : null;

                // action_input 可以是对象或字符串
                Map<String, Object> actionInput = null;
                if (node.has("action_input") || node.has("actionInput")) {
                    JsonNode inputNode = node.has("action_input")
                            ? node.get("action_input")
                            : node.get("actionInput");
                    if (inputNode.isObject()) {
                        actionInput = objectMapper.convertValue(inputNode, Map.class);
                    } else if (inputNode.isTextual()) {
                        // 尝试解析字符串中的JSON
                        try {
                            JsonNode parsed = objectMapper.readTree(inputNode.asText());
                            actionInput = objectMapper.convertValue(parsed, Map.class);
                        } catch (Exception e) {
                            // 不是JSON，保持原样
                            actionInput = new java.util.HashMap<>();
                            actionInput.put("input", inputNode.asText());
                        }
                    }
                }

                if (action != null && !action.trim().isEmpty() && !"finish".equals(action)) {
                    return ReActStep.builder()
                            .stepType(ReActStep.StepType.ACTION)
                            .thought(thought)
                            .actionName(action.trim())
                            .actionInput(actionInput)
                            .stepNumber(stepNumber)
                            .build();
                }
            }

            return null;
        } catch (Exception e) {
            // 解析失败，回退到标签格式
            return null;
        }
    }

    /**
     * 解析标签格式（Thought:/Action:/Action Input:）
     */
    private ReActStep parseTagFormat(String text, int stepNumber) {
        // 检查是否有最终答案
        Matcher finalMatcher = FINAL_ANSWER_PATTERN.matcher(text);
        if (finalMatcher.find()) {
            String finalAnswer = finalMatcher.group(1).trim();
            Matcher thoughtMatcher = THOUGHT_PATTERN.matcher(text);
            String thought = thoughtMatcher.find() ? thoughtMatcher.group(1).trim() : null;
            return ReActStep.builder()
                    .stepType(ReActStep.StepType.FINAL_ANSWER)
                    .thought(thought)
                    .finalAnswer(finalAnswer)
                    .stepNumber(stepNumber)
                    .build();
        }

        // 提取各个部分
        Matcher thoughtMatcher = THOUGHT_PATTERN.matcher(text);
        Matcher actionMatcher = ACTION_PATTERN.matcher(text);
        Matcher inputMatcher = ACTION_INPUT_PATTERN.matcher(text);

        String thought = thoughtMatcher.find() ? thoughtMatcher.group(1).trim() : null;
        String action = actionMatcher.find() ? actionMatcher.group(1).trim() : null;
        String inputStr = inputMatcher.find() ? inputMatcher.group(1).trim() : null;

        // 如果没有找到 action 但有最终答案的 JSON 格式
        if (action == null || action.isEmpty()) {
            Matcher finalJsonMatcher = FINAL_ANSWER_JSON_PATTERN.matcher(text);
            if (finalJsonMatcher.find()) {
                String finalAnswer = finalJsonMatcher.group(1).trim();
                return ReActStep.builder()
                        .stepType(ReActStep.StepType.FINAL_ANSWER)
                        .thought(thought)
                        .finalAnswer(finalAnswer)
                        .stepNumber(stepNumber)
                        .build();
            }
        }

        // 解析 action input
        Map<String, Object> actionInput = null;
        if (inputStr != null && !inputStr.isEmpty()) {
            try {
                JsonNode inputNode = objectMapper.readTree(inputStr);
                actionInput = objectMapper.convertValue(inputNode, Map.class);
            } catch (Exception e) {
                // 解析失败，作为单值
                actionInput = new java.util.HashMap<>();
                actionInput.put("input", inputStr);
            }
        }

        if (action != null && !action.isEmpty()) {
            if ("finish".equals(action.toLowerCase()) || "final_answer".equals(action.toLowerCase())) {
                // finish action 表示最终答案
                String finalAnswer = inputStr != null ? inputStr : thought;
                return ReActStep.builder()
                        .stepType(ReActStep.StepType.FINAL_ANSWER)
                        .thought(thought)
                        .finalAnswer(finalAnswer)
                        .stepNumber(stepNumber)
                        .build();
            }
            return ReActStep.builder()
                    .stepType(ReActStep.StepType.ACTION)
                    .thought(thought)
                    .actionName(action)
                    .actionInput(actionInput)
                    .stepNumber(stepNumber)
                    .build();
        }

        // 如果只有 Thought，仍然返回
        if (thought != null && !thought.isEmpty()) {
            return ReActStep.builder()
                    .stepType(ReActStep.StepType.THOUGHT)
                    .thought(thought)
                    .stepNumber(stepNumber)
                    .build();
        }

        // 无法解析，将整个文本作为最终答案
        return ReActStep.builder()
                .stepType(ReActStep.StepType.FINAL_ANSWER)
                .finalAnswer(text)
                .stepNumber(stepNumber)
                .build();
    }

    /**
     * 生成格式说明，放入 system prompt
     */
    public String getFormatInstructions() {
        ObjectNode example = objectMapper.createObjectNode();
        example.put("thought", "我需要搜索北京的景点信息");
        example.put("action", "attractions");
        ObjectNode actionInput = example.putObject("action_input");
        actionInput.put("city", "北京");
        actionInput.put("keyword", "景点");

        ObjectNode finalExample = objectMapper.createObjectNode();
        finalExample.put("thought", "我已经收集了足够信息，可以生成最终行程了");
        finalExample.put("final_answer", "### 北京三日旅行规划...");

        try {
            return "你必须严格按照以下JSON格式输出你的思考和行动：\n" +
                    "\n" +
                    "如果你需要调用工具获取信息，输出：\n" +
                    "```json\n" +
                    objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(example) +
                    "\n```\n" +
                    "\n" +
                    "如果你已经收集了足够信息，可以回答用户问题，输出最终答案：\n" +
                    "```json\n" +
                    objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(finalExample) +
                    "\n```\n" +
                    "\n" +
                    "记住：你输出的必须是一个完整的JSON对象，不要有多余的解释文字在JSON之外。";
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            // 不会发生，fallback to simple text
            return "你必须严格按照以下JSON格式输出你的思考和行动：\n" +
                    "\n" +
                    "如果你需要调用工具获取信息，输出：\n" +
                    "{\"thought\": \"...\", \"action\": \"tool_name\", \"action_input\": {key: value}}\n" +
                    "\n" +
                    "如果你已经收集了足够信息，输出最终答案：\n" +
                    "{\"thought\": \"...\", \"final_answer\": \"...\"}\n";
        }
    }
}
