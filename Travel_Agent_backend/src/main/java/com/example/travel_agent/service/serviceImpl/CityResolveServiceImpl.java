package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.service.CityResolveService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CityResolveServiceImpl implements CityResolveService {
    private static final String AMAP_GEOCODE_URL = "https://restapi.amap.com/v3/geocode/geo";

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private Map<String, String> localApiKeys;

    @Value("${travel.tools.amap-key:}")
    private String amapKey;

    @Value("${travel.tools.api-key-file:}")
    private String apiKeyFile;

    @Autowired
    public CityResolveServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public Destination resolveDestination(String query) {
        String candidate = extractCandidate(query);
        Destination destination = resolveByAmap(candidate);
        if (destination == null) {
            throw new RuntimeException("未识别到有效目的地，请输入例如“我要去全椒3天”这样的旅行需求");
        }
        return destination;
    }

    private String extractCandidate(String query) {
        if (query == null || query.trim().isEmpty()) {
            throw new RuntimeException("未识别到目的地，请输入例如“我要去全椒3天”这样的旅行需求");
        }
        String text = query.trim();

        String[] patterns = {
                "(?:想去|我要去|我想去|准备去|计划去|打算去|去|到|前往)([\\u4e00-\\u9fa5]{2,12}?)(?:市|县|区|州)?(?:\\d+天|[一二三四五六七八九十]+天|旅行|旅游|游|玩|看|逛|$|，|,|。|\\s)",
                "([\\u4e00-\\u9fa5]{2,12}?)(?:市|县|区|州)?(?:\\d+天|[一二三四五六七八九十]+天)(?:旅行|旅游|游|玩)?",
                "(?:目的地|城市)是([\\u4e00-\\u9fa5]{2,12}?)(?:市|县|区|州)?(?:$|，|,|。|\\s)",
                "(?:有没有|推荐|找找|想看|想逛|想体验|安排)([\\u4e00-\\u9fa5]{2,12}?)(?:市|县|区|州)?(?:比较)?(?:小众|冷门|热门|经典|好玩|值得去)?(?:的)?(?:景点|园林|酒店|住宿|路线|行程|攻略|玩法)",
                "([\\u4e00-\\u9fa5]{2,12}?)(?:市|县|区|州)?(?:比较)?(?:小众|冷门|热门|经典|好玩|值得去)?(?:的)?(?:景点|园林|酒店|住宿|路线|行程|攻略|玩法)"
        };
        for (String regex : patterns) {
            Matcher matcher = Pattern.compile(regex).matcher(text);
            if (matcher.find()) {
                String candidate = cleanCandidate(matcher.group(1));
                if (candidate.length() >= 2 && !isInvalidDestinationWord(candidate)) {
                    return candidate;
                }
            }
        }

        throw new RuntimeException("未识别到目的地，请输入例如“我要去全椒3天”这样的旅行需求");
    }

    private String cleanCandidate(String candidate) {
        if (candidate == null) {
            return "";
        }
        return candidate
                .replace("一下", "")
                .replace("一个", "")
                .replace("重点", "")
                .replace("目的地", "")
                .replace("城市", "")
                .trim();
    }

    private boolean isInvalidDestinationWord(String candidate) {
        if (isBlank(candidate)) {
            return true;
        }
        String value = candidate.trim();
        return "哪里".equals(value)
                || "哪儿".equals(value)
                || "哪边".equals(value)
                || "哪处".equals(value)
                || "何处".equals(value)
                || "什么地方".equals(value)
                || "某地".equals(value)
                || "目的地".equals(value)
                || "城市".equals(value);
    }

    private Destination resolveByAmap(String candidate) {
        URI uri = UriComponentsBuilder.fromHttpUrl(AMAP_GEOCODE_URL)
                .queryParam("key", getAmapKey())
                .queryParam("address", candidate)
                .queryParam("output", "JSON")
                .build().encode().toUri();
        String body = getForString(uri, "高德地理编码请求失败");
        JsonNode root = readJson(body);
        if (!"1".equals(root.path("status").asText())) {
            throw new RuntimeException("高德地理编码失败: " + root.path("info").asText());
        }

        JsonNode geocodes = root.path("geocodes");
        if (!geocodes.isArray() || geocodes.size() == 0) {
            return null;
        }

        JsonNode geo = geocodes.get(0);
        Destination destination = new Destination();
        destination.setQueryName(candidate);
        destination.setProvince(text(geo, "province"));
        destination.setCity(text(geo, "city"));
        destination.setDistrict(text(geo, "district"));
        destination.setAdcode(text(geo, "adcode"));
        destination.setLocation(text(geo, "location"));
        destination.setName(firstNotBlank(destination.getDistrict(), destination.getCity(), candidate));
        return destination;
    }

    private String getAmapKey() {
        String key = firstNotBlank(amapKey, System.getenv("AMAP_API_KEY"), readLocalKey("高德地图"));
        if (isBlank(key)) {
            throw new RuntimeException("未配置高德地图API Key，请设置 AMAP_API_KEY 或 travel.tools.amap-key");
        }
        return key;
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
                if (trimmed.contains("高德地图") || trimmed.contains("AMap")) {
                    String value = valueAfterColon(trimmed);
                    if (!isBlank(value)) {
                        localApiKeys.put("高德地图", value);
                        pendingMarker = null;
                    } else {
                        pendingMarker = "高德地图";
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
}
