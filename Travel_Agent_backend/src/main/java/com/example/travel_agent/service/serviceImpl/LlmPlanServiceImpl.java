package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.service.LlmPlanService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LlmPlanServiceImpl implements LlmPlanService {
    private static final String DEEPSEEK_CHAT_URL = "https://api.deepseek.com/chat/completions";

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private Map<String, String> localApiKeys;

    @Value("${travel.llm.deepseek-key:}")
    private String deepseekKey;

    @Value("${travel.llm.model:deepseek-chat}")
    private String model;

    @Value("${travel.tools.api-key-file:}")
    private String apiKeyFile;

    @Autowired
    public LlmPlanServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public String generateGeneralReply(String query) {
        return generateGeneralReply(query, null);
    }

    @Override
    public String generateGeneralReply(String query, String overrideModel) {
        return generateGeneralReply(query, overrideModel, null);
    }

    @Override
    public String generateGeneralReply(String query, String overrideModel, String extraSystemPrompt) {
        if (isBlank(query)) {
            throw new RuntimeException("问题不能为空");
        }
        return callDeepSeek(generalMessages(query, extraSystemPrompt), 0.3, overrideModel);
    }

    @Override
    public String parseTravelIntent(String query) {
        return parseTravelIntent(query, null);
    }

    @Override
    public String parseTravelIntent(String query, String overrideModel) {
        return parseTravelIntent(query, overrideModel, null);
    }

    @Override
    public String parseTravelIntent(String query, String overrideModel, String extraSystemPrompt) {
        if (isBlank(query)) {
            throw new RuntimeException("旅行需求不能为空");
        }
        return callDeepSeek(intentMessages(query, extraSystemPrompt), 0.1, overrideModel);
    }

    @Override
    public String generateTravelPlan(String query,
                                     String city,
                                     int days,
                                     Object attractionResult,
                                     Object hotelResult,
                                     Object weatherResult) {
        return generateTravelPlan(query, city, days, null, attractionResult, hotelResult, weatherResult, null);
    }

    @Override
    public String generateTravelPlan(String query,
                                     String city,
                                     int days,
                                     Object intent,
                                     Object attractionResult,
                                     Object hotelResult,
                                     Object weatherResult) {
        return generateTravelPlan(query, city, days, intent, attractionResult, hotelResult, weatherResult, null);
    }

    @Override
    public String generateTravelPlan(String query,
                                     String city,
                                     int days,
                                     Object attractionResult,
                                     Object hotelResult,
                                     Object weatherResult,
                                     String overrideModel) {
        return generateTravelPlan(query, city, days, null, attractionResult, hotelResult, weatherResult, overrideModel);
    }

    @Override
    public String generateTravelPlan(String query,
                                     String city,
                                     int days,
                                     Object intent,
                                     Object attractionResult,
                                     Object hotelResult,
                                     Object weatherResult,
                                     String overrideModel) {
        return generateTravelPlan(query, city, days, intent, attractionResult, hotelResult, weatherResult, overrideModel, null);
    }

    @Override
    public String generateTravelPlan(String query,
                                     String city,
                                     int days,
                                     Object intent,
                                     Object attractionResult,
                                     Object hotelResult,
                                     Object weatherResult,
                                     String overrideModel,
                                     String extraSystemPrompt) {
        return callDeepSeek(messages(query, city, days, intent, attractionResult, hotelResult, weatherResult, extraSystemPrompt), 0.7, overrideModel);
    }

    private String callDeepSeek(List<Map<String, Object>> messages, double temperature, String overrideModel) {
        String key = getDeepseekKey();
        if (isBlank(key)) {
            throw new RuntimeException("未配置DeepSeek API Key，请设置 DEEPSEEK_API_KEY 或 travel.llm.deepseek-key");
        }

        String effectiveModel = firstNotBlank(overrideModel, model, "deepseek-chat");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(key);

        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", effectiveModel);
        body.put("temperature", temperature);
        body.put("stream", false);
        body.put("messages", messages);

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    DEEPSEEK_CHAT_URL,
                    new HttpEntity<Map<String, Object>>(body, headers),
                    String.class
            );
            JsonNode root = objectMapper.readTree(response.getBody());
            String content = root.path("choices").path(0).path("message").path("content").asText();
            if (isBlank(content)) {
                throw new RuntimeException("DeepSeek未返回规划内容");
            }
            return content.trim();
        } catch (RestClientException e) {
            throw new RuntimeException("DeepSeek调用失败: " + e.getMessage());
        } catch (Exception e) {
            throw new RuntimeException("DeepSeek响应解析失败: " + e.getMessage());
        }
    }

    private List<Map<String, Object>> generalMessages(String query) {
        return generalMessages(query, null);
    }

    private List<Map<String, Object>> generalMessages(String query, String extraSystemPrompt) {
        List<Map<String, Object>> messages = new ArrayList<Map<String, Object>>();
        String systemPrompt = "你是智能旅行规划系统中的通用问答助手。用户的问题如果不是旅行规划，也要正常、准确、简洁地回答。"
                + "如果用户询问你的身份，请说明你主要是智能旅行规划助手，也可以回答简单通用问题。"
                + "不要强行要求用户输入旅行目的地。";
        if (extraSystemPrompt != null && !extraSystemPrompt.trim().isEmpty()) {
            systemPrompt = systemPrompt + "\n\n" + extraSystemPrompt;
        }
        messages.add(message("system", systemPrompt));
        messages.add(message("user", query));
        return messages;
    }

    private List<Map<String, Object>> intentMessages(String query) {
        return intentMessages(query, null);
    }

    private List<Map<String, Object>> intentMessages(String query, String extraSystemPrompt) {
        List<Map<String, Object>> messages = new ArrayList<Map<String, Object>>();
        String systemPrompt = "你是旅行规划Agent的需求解析器。只输出合法JSON，不要输出Markdown、解释、代码块。"
                        + "如果用户不是旅行规划需求，isTravelPlanning=false，其余字段尽量为空。"
                        + "JSON字段固定为：isTravelPlanning(boolean), destination(string), days(number), companions(array), interests(array), mustVisit(array), avoid(array), budget(string), pace(string), timeRequirements(array), attractionKeywords(array), hotelKeywords(array), notes(array)。"
                        + "如果提供了历史知识，只继承可复用的用户偏好、节奏、避开项和风格，不要把历史知识中的旧目的地、旧酒店、旧天气或旧景点当成本次目的地。"
                        + "当当前输入没有明确偏好时，可以从历史知识中补全interests、avoid、pace、attractionKeywords。";
        if (extraSystemPrompt != null && !extraSystemPrompt.trim().isEmpty()) {
            systemPrompt = systemPrompt + "\n\n" + extraSystemPrompt;
        }
        messages.add(message("system", systemPrompt));
        messages.add(message("user",
                "请从以下用户输入中提取结构化旅行需求。"
                        + "destination只填写真实目的地名，不要填写“哪里/目的地/城市”等疑问词。"
                        + "days没有明确说明时填3。"
                        + "attractionKeywords用于地图景点搜索，应短而具体，例如“园林”“网师园”“博物馆”；hotelKeywords用于酒店搜索，例如“网师园 酒店”。\n\n"
                        + "用户输入：" + query));
        return messages;
    }

    private List<Map<String, Object>> messages(String query,
                                               String city,
                                               int days,
                                               Object intent,
                                               Object attractionResult,
                                               Object hotelResult,
                                               Object weatherResult) {
        return messages(query, city, days, intent, attractionResult, hotelResult, weatherResult, null);
    }

    private List<Map<String, Object>> messages(String query,
                                               String city,
                                               int days,
                                               Object intent,
                                               Object attractionResult,
                                               Object hotelResult,
                                               Object weatherResult,
                                               String extraSystemPrompt) {
        List<Map<String, Object>> messages = new ArrayList<Map<String, Object>>();
        String systemPrompt = "你是智能旅行规划Agent。请基于工具返回的真实景点、酒店和天气信息生成可执行的中文旅行规划。"
                + "输出必须是Markdown，不要使用emoji或特殊装饰符号；不要编造不存在的具体票价或营业时间；不确定的信息请提示用户提前核验。";
        if (extraSystemPrompt != null && !extraSystemPrompt.trim().isEmpty()) {
            systemPrompt = systemPrompt + "\n\n" + extraSystemPrompt;
        }
        messages.add(message("system", systemPrompt));
        messages.add(message("user",
                "用户原始需求：" + query + "\n"
                        + "目的地：" + city + "\n"
                        + "天数：" + days + "\n"
                        + "结构化需求解析：" + String.valueOf(intent) + "\n"
                        + "景点工具结果：" + String.valueOf(attractionResult) + "\n"
                        + "酒店工具结果：" + String.valueOf(hotelResult) + "\n"
                        + "天气工具结果：" + String.valueOf(weatherResult) + "\n\n"
                        + "请严格尊重结构化需求中的mustVisit和avoid；如果工具结果与用户偏好冲突，请明确说明并给出替代方案。"
                        + "请生成包含每日上午/下午/晚上安排、住宿区域建议、交通建议、风险与备选方案的旅行规划。"));
        return messages;
    }

    private Map<String, Object> message(String role, String content) {
        Map<String, Object> message = new LinkedHashMap<String, Object>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private String getDeepseekKey() {
        return firstNotBlank(deepseekKey, System.getenv("DEEPSEEK_API_KEY"), readLocalKey("DeepSeek"));
    }

    private String readLocalKey(String marker) {
        Map<String, String> keys = loadLocalApiKeys();
        return keys.get(marker);
    }

    private Map<String, String> loadLocalApiKeys() {
        if (localApiKeys != null) {
            return localApiKeys;
        }
        localApiKeys = new HashMap<String, String>();
        File file = resolveApiKeyFile();
        if (file == null || !file.exists()) {
            return localApiKeys;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String pendingMarker = null;
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("##")) {
                    continue;
                }

                String marker = markerOf(trimmed);
                if (marker != null) {
                    String value = valueAfterColon(trimmed);
                    if (!isBlank(value)) {
                        localApiKeys.put(marker, value);
                        pendingMarker = null;
                    } else {
                        pendingMarker = marker;
                    }
                    continue;
                }

                if (pendingMarker != null && !isBlank(trimmed)) {
                    localApiKeys.put(pendingMarker, trimmed);
                    pendingMarker = null;
                }
            }
        } catch (Exception ignored) {
            localApiKeys.clear();
        }
        return localApiKeys;
    }

    private File resolveApiKeyFile() {
        if (!isBlank(apiKeyFile)) {
            return new File(apiKeyFile);
        }
        String userHome = System.getProperty("user.home");
        if (isBlank(userHome)) {
            return null;
        }
        return new File(userHome + File.separator + "Desktop" + File.separator + "项目APIkey.txt");
    }

    private String markerOf(String line) {
        if (line.contains("DeepSeek")) {
            return "DeepSeek";
        }
        return null;
    }

    private String valueAfterColon(String line) {
        int index = Math.max(line.lastIndexOf(':'), line.lastIndexOf('：'));
        if (index < 0 || index + 1 >= line.length()) {
            return null;
        }
        return line.substring(index + 1).trim();
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (!isBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override
    public String generateWithTools(String fullPrompt, String model) {
        if (isBlank(fullPrompt)) {
            throw new RuntimeException("提示词不能为空");
        }
        List<Map<String, Object>> messages = new ArrayList<Map<String, Object>>();
        messages.add(message("user", fullPrompt));
        // ReAct需要较高的温度来支持探索，但不要太高保证确定性
        return callDeepSeek(messages, 0.5, model);
    }
}
