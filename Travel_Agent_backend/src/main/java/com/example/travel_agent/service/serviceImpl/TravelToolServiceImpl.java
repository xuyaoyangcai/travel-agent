package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.ToolConfig;
import com.example.travel_agent.po.ToolUserPreference;
import com.example.travel_agent.repository.ToolConfigRepository;
import com.example.travel_agent.repository.ToolUserPreferenceRepository;
import com.example.travel_agent.service.TravelToolService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TravelToolServiceImpl implements TravelToolService {
    private static final String AMAP_PLACE_URL = "https://restapi.amap.com/v3/place/text";
    private static final String AMAP_REGEOCODE_URL = "https://restapi.amap.com/v3/geocode/regeo";
    private static final String AMAP_WEATHER_URL = "https://restapi.amap.com/v3/weather/weatherInfo";
    private static final String QWEATHER_NOW_URL = "https://devapi.qweather.com/v7/weather/now";

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final ToolConfigRepository toolConfigRepository;
    private final ToolUserPreferenceRepository preferenceRepository;
    private Map<String, String> localApiKeys;

    @Value("${travel.tools.amap-key:}")
    private String amapKey;

    @Value("${travel.tools.qweather-key:}")
    private String qweatherKey;

    @Value("${travel.tools.api-key-file:}")
    private String apiKeyFile;

    @Autowired
    public TravelToolServiceImpl(ObjectMapper objectMapper,
                                 ToolConfigRepository toolConfigRepository,
                                 ToolUserPreferenceRepository preferenceRepository) {
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
        this.toolConfigRepository = toolConfigRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Override
    public Object callTool(String toolName, Map<String, Object> params) {
        return callTool(toolName, params, null);
    }

    @Override
    public Object callTool(String toolName, Map<String, Object> params, Integer userId) {
        if (toolName == null || toolName.trim().isEmpty()) {
            return toolError("工具名称不能为空");
        }
        String normalized = toolName.trim().toLowerCase();

        // 检查工具是否在 tool_configs 中启用
        Optional<ToolConfig> configOpt = toolConfigRepository.findByToolName(normalized);
        if (configOpt.isPresent() && !isToolEnabledForUser(configOpt.get(), userId)) {
            return toolError("工具已禁用: " + toolName + "，请在工具管理中启用该工具后再试");
        }

        try {
            if ("attractions".equals(normalized)) {
                return attractions(params);
            }
            if ("hotels".equals(normalized)) {
                return hotels(params);
            }
            if ("weather".equals(normalized)) {
                return weather(params);
            }
            if (configOpt.isPresent() && "custom".equalsIgnoreCase(configOpt.get().getApiType())) {
                return customHttpTool(configOpt.get(), params);
            }
            return toolError("不支持的工具: " + toolName);
        } catch (RuntimeException e) {
            return toolError(e.getMessage());
        }
    }

    private boolean isToolEnabledForUser(ToolConfig config, Integer userId) {
        if (config == null) {
            return true;
        }
        if (userId != null) {
            Optional<ToolUserPreference> pref = preferenceRepository.findByUserIdAndToolName(userId, config.getToolName());
            if (pref.isPresent()) {
                return Boolean.TRUE.equals(pref.get().getEnabled());
            }
        }
        if (Boolean.TRUE.equals(config.getIsBuiltin())) {
            return true;
        }
        return config.getEnabled() == null || Boolean.TRUE.equals(config.getEnabled());
    }

    private String toolError(String message) {
        return "{\"error\": true, \"message\": \"" + message.replace("\"", "'") + "\"}";
    }

    private String attractions(Map<String, Object> params) {
        String city = requireString(params, "city");
        String keyword = optionalString(params, "keyword", "景点");
        String adcode = optionalString(params, "adcode", null);
        return searchAmapPlaces(city, adcode, keyword, "110000", false);
    }

    private String hotels(Map<String, Object> params) {
        String city = requireString(params, "city");
        String keyword = optionalString(params, "keyword", "酒店");
        String adcode = optionalString(params, "adcode", null);
        return searchAmapPlaces(city, adcode, keyword, "100000", true);
    }

    private String weather(Map<String, Object> params) {
        double lng = requireDouble(params, "lng");
        double lat = requireDouble(params, "lat");

        try {
            String key = getQWeatherKey();
            if (!isBlank(key)) {
                return qWeatherNow(lng, lat, key);
            }
        } catch (RuntimeException ignored) {
            // 和风天气不可用时，回退到高德天气，保证工具尽可能可用。
        }
        return amapWeather(lng, lat);
    }

    private String customHttpTool(ToolConfig config, Map<String, Object> params) {
        String endpoint = config.getEndpoint();
        if (isBlank(endpoint)) {
            throw new RuntimeException("自定义工具未配置API端点");
        }
        String methodName = optionalString(params, "_method", "GET").trim().toUpperCase();
        HttpHeaders headers = buildCustomHeaders(config, params);
        Map<String, Object> cleanParams = new LinkedHashMap<String, Object>();
        if (params != null) {
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                String key = entry.getKey();
                if (key == null || key.startsWith("_")) {
                    continue;
                }
                cleanParams.put(key, entry.getValue());
            }
        }

        try {
            ResponseEntity<String> response;
            if ("POST".equals(methodName)) {
                response = restTemplate.exchange(endpoint, HttpMethod.POST, new HttpEntity<Map<String, Object>>(cleanParams, headers), String.class);
            } else {
                UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(endpoint);
                for (Map.Entry<String, Object> entry : cleanParams.entrySet()) {
                    builder.queryParam(entry.getKey(), entry.getValue());
                }
                response = restTemplate.exchange(builder.build().encode().toUri(), HttpMethod.GET, new HttpEntity<Object>(headers), String.class);
            }
            Map<String, Object> result = new LinkedHashMap<String, Object>();
            result.put("source", config.getDisplayName() != null ? config.getDisplayName() : config.getToolName());
            result.put("method", methodName);
            result.put("status", response.getStatusCodeValue());
            result.put("body", response.getBody());
            return toJson(result);
        } catch (Exception e) {
            throw new RuntimeException("自定义工具调用失败: " + e.getMessage());
        }
    }

    private HttpHeaders buildCustomHeaders(ToolConfig config, Map<String, Object> params) {
        HttpHeaders headers = new HttpHeaders();
        if (!isBlank(config.getHeadersSchema())) {
            try {
                JsonNode node = objectMapper.readTree(config.getHeadersSchema());
                if (node.isObject()) {
                    node.fields().forEachRemaining(entry -> headers.set(entry.getKey(), entry.getValue().asText()));
                }
            } catch (Exception ignored) {
            }
        }
        if (params != null && params.get("_headers") instanceof Map) {
            Map<?, ?> customHeaders = (Map<?, ?>) params.get("_headers");
            for (Map.Entry<?, ?> entry : customHeaders.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    headers.set(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                }
            }
        }
        if (!headers.containsKey(HttpHeaders.ACCEPT)) {
            headers.set(HttpHeaders.ACCEPT, "application/json,text/plain,*/*");
        }
        if (!headers.containsKey(HttpHeaders.CONTENT_TYPE)) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        return headers;
    }

    private String searchAmapPlaces(String city, String adcode, String keyword, String typeCode, boolean hotel) {
        String searchCity = isBlank(adcode) ? city : adcode;
        String body = requestAmapPlaces(searchCity, keyword, typeCode);
        JsonNode root = readJson(body);
        ensureAmapSuccess(root, "高德地点搜索失败");

        JsonNode pois = root.path("pois");
        if (!pois.isArray() || pois.size() == 0) {
            body = requestAmapPlaces(searchCity, keyword, null);
            root = readJson(body);
            ensureAmapSuccess(root, "高德地点搜索失败");
            pois = root.path("pois");
        }

        List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
        if (pois.isArray()) {
            int limit = Math.min(pois.size(), 10);
            for (int i = 0; i < limit; i++) {
                JsonNode poi = pois.get(i);
                if (hotel) {
                    items.add(hotel(poi));
                } else {
                    items.add(place(poi));
                }
            }
        }
        return toJson(items);
    }

    private String requestAmapPlaces(String city, String keyword, String typeCode) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(AMAP_PLACE_URL)
                .queryParam("key", getAmapKey())
                .queryParam("keywords", keyword)
                .queryParam("city", city)
                .queryParam("citylimit", "true")
                .queryParam("offset", "10")
                .queryParam("page", "1")
                .queryParam("extensions", "base")
                .queryParam("output", "JSON");
        if (!isBlank(typeCode)) {
            builder.queryParam("types", typeCode);
        }
        return getForString(builder.build().encode().toUri(), "高德地点搜索请求失败");
    }

    private String qWeatherNow(double lng, double lat, String key) {
        String location = lng + "," + lat;
        String body = getForString(UriComponentsBuilder.fromHttpUrl(QWEATHER_NOW_URL)
                .queryParam("location", location)
                .queryParam("key", key)
                .build().encode().toUri(), "和风天气请求失败");
        JsonNode root = readJson(body);
        if (!"200".equals(root.path("code").asText())) {
            throw new RuntimeException("和风天气返回异常: " + root.path("code").asText());
        }

        JsonNode now = root.path("now");
        return "当前温度: " + text(now, "temp") + "℃, 天气: " + text(now, "text")
                + ", 风向: " + text(now, "windDir") + " " + text(now, "windScale") + "级"
                + ", 相对湿度: " + text(now, "humidity") + "%";
    }

    private String amapWeather(double lng, double lat) {
        String adcode = amapAdcode(lng, lat);
        String body = getForString(UriComponentsBuilder.fromHttpUrl(AMAP_WEATHER_URL)
                .queryParam("key", getAmapKey())
                .queryParam("city", adcode)
                .queryParam("extensions", "base")
                .queryParam("output", "JSON")
                .build().encode().toUri(), "高德天气请求失败");
        JsonNode root = readJson(body);
        ensureAmapSuccess(root, "高德天气查询失败");

        JsonNode lives = root.path("lives");
        if (!lives.isArray() || lives.size() == 0) {
            throw new RuntimeException("高德天气未返回实时天气数据");
        }
        JsonNode live = lives.get(0);
        return "当前温度: " + text(live, "temperature") + "℃, 天气: " + text(live, "weather")
                + ", 风向: " + text(live, "winddirection") + "风 " + text(live, "windpower") + "级"
                + ", 相对湿度: " + text(live, "humidity") + "%";
    }

    private String amapAdcode(double lng, double lat) {
        String location = lng + "," + lat;
        String body = getForString(UriComponentsBuilder.fromHttpUrl(AMAP_REGEOCODE_URL)
                .queryParam("key", getAmapKey())
                .queryParam("location", location)
                .queryParam("extensions", "base")
                .queryParam("output", "JSON")
                .build().encode().toUri(), "高德逆地理编码请求失败");
        JsonNode root = readJson(body);
        ensureAmapSuccess(root, "高德逆地理编码失败");

        String adcode = text(root.path("regeocode").path("addressComponent"), "adcode");
        if (isBlank(adcode)) {
            throw new RuntimeException("未能根据经纬度解析城市编码");
        }
        return adcode;
    }

    private Map<String, Object> place(JsonNode poi) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("id", text(poi, "id"));
        item.put("name", text(poi, "name"));
        item.put("address", text(poi, "address"));
        item.put("typecode", text(poi, "typecode"));
        item.put("pname", text(poi, "pname"));
        item.put("cityname", text(poi, "cityname"));
        item.put("adname", text(poi, "adname"));
        item.put("location", text(poi, "location"));
        item.put("tip", "真实数据来源: 高德地图");
        return item;
    }

    private Map<String, Object> hotel(JsonNode poi) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("id", text(poi, "id"));
        item.put("name", text(poi, "name"));
        item.put("address", text(poi, "address"));
        item.put("phone", text(poi, "tel"));
        item.put("pname", text(poi, "pname"));
        item.put("cityname", text(poi, "cityname"));
        item.put("adname", text(poi, "adname"));
        item.put("location", text(poi, "location"));
        item.put("tip", "真实数据来源: 高德地图");
        return item;
    }

    private String requireString(Map<String, Object> params, String key) {
        String value = optionalString(params, key, null);
        if (value == null || value.trim().isEmpty()) {
            throw new RuntimeException(key + "不能为空");
        }
        if ("city".equals(key) && ("目的地".equals(value.trim()) || "城市".equals(value.trim()))) {
            throw new RuntimeException("未识别到有效城市，不能使用“" + value.trim() + "”调用旅行工具");
        }
        return value.trim();
    }

    private String optionalString(Map<String, Object> params, String key, String defaultValue) {
        if (params == null || params.get(key) == null) {
            return defaultValue;
        }
        return String.valueOf(params.get(key));
    }

    private double requireDouble(Map<String, Object> params, String key) {
        if (params == null || params.get(key) == null) {
            throw new RuntimeException(key + "不能为空");
        }
        Object value = params.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new RuntimeException(key + "必须是数字");
        }
    }

    private String getAmapKey() {
        String key = firstNotBlank(amapKey, System.getenv("AMAP_API_KEY"), readLocalKey("高德地图"));
        if (isBlank(key)) {
            throw new RuntimeException("未配置高德地图API Key，请设置 AMAP_API_KEY 或 travel.tools.amap-key");
        }
        return key;
    }

    private String getQWeatherKey() {
        return firstNotBlank(qweatherKey, System.getenv("QWEATHER_API_KEY"), readLocalKey("和风天气"));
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

    private String getForString(URI uri, String message) {
        try {
            return restTemplate.getForObject(uri, String.class);
        } catch (RestClientException e) {
            throw new RuntimeException(message + ": " + e.getMessage());
        }
    }

    private JsonNode readJson(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw new RuntimeException("第三方接口返回数据解析失败");
        }
    }

    private void ensureAmapSuccess(JsonNode root, String message) {
        if (!"1".equals(root.path("status").asText())) {
            String info = root.path("info").asText();
            String infocode = root.path("infocode").asText();
            throw new RuntimeException(message + ": " + info + "(" + infocode + ")");
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value == null || value.isMissingNode() || value.isNull() || value.isArray() || value.isObject()) {
            return "";
        }
        return value.asText("");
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

    private String toJson(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception e) {
            throw new RuntimeException("工具结果序列化失败");
        }
    }
}
