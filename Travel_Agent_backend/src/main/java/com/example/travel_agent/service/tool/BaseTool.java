package com.example.travel_agent.service.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 工具基类
 * 提供通用的参数校验、API Key读取、HTTP请求等辅助方法
 */
public abstract class BaseTool implements Tool {

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected RestTemplate restTemplate;

    /**
     * 必填字符串参数校验
     */
    protected String requireString(Map<String, Object> params, String key) {
        String value = optionalString(params, key, null);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(key + "不能为空");
        }
        if ("city".equals(key) && ("目的地".equals(value.trim()) || "城市".equals(value.trim()))) {
            throw new IllegalArgumentException("未识别到有效城市，不能使用“" + value.trim() + "”调用旅行工具");
        }
        return value.trim();
    }

    /**
     * 可选字符串参数
     */
    protected String optionalString(Map<String, Object> params, String key, String defaultValue) {
        if (params == null || params.get(key) == null) {
            return defaultValue;
        }
        return String.valueOf(params.get(key));
    }

    /**
     * 必填双精度参数校验
     */
    protected double requireDouble(Map<String, Object> params, String key) {
        if (params == null || params.get(key) == null) {
            throw new IllegalArgumentException(key + "不能为空");
        }
        Object value = params.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + "必须是数字");
        }
    }

    /**
     * 判断字符串是否为空
     */
    protected boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 返回第一个非空值
     */
    protected String firstNotBlank(String... values) {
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

    /**
     * 从JsonNode读取文本字段
     */
    protected String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value == null || value.isMissingNode() || value.isNull() || value.isArray() || value.isObject()) {
            return "";
        }
        return value.asText("");
    }

    /**
     * 对象转JSON字符串
     */
    protected String toJson(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception e) {
            throw new RuntimeException("工具结果序列化失败: " + e.getMessage());
        }
    }

    /**
     * 解析JSON字符串
     */
    protected JsonNode readJson(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw new RuntimeException("第三方接口返回数据解析失败: " + e.getMessage());
        }
    }

    /**
     * 读取本地API Key
     */
    protected String readLocalKey(String marker, String apiKeyFile) {
        Map<String, String> keys = loadLocalApiKeys(apiKeyFile);
        return keys.get(marker);
    }

    private Map<String, String> loadLocalApiKeys(String apiKeyFile) {
        Map<String, String> localApiKeys = new HashMap<>();
        File file = resolveApiKeyFile(apiKeyFile);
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

    private File resolveApiKeyFile(String apiKeyFile) {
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
        if (line.contains("高德地图") || line.contains("AMap")) {
            return "高德地图";
        }
        if (line.contains("和风天气") || line.contains("QWeather")) {
            return "和风天气";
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
}
