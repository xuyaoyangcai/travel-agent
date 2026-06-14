package com.example.travel_agent.service.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * 天气查询工具
 * 根据经纬度查询实时天气信息，优先使用和风天气，失败回退到高德天气
 */
@Component
public class WeatherTool extends BaseTool {

    private static final String AMAP_REGEOCODE_URL = "https://restapi.amap.com/v3/geocode/regeo";
    private static final String AMAP_WEATHER_URL = "https://restapi.amap.com/v3/weather/weatherInfo";
    private static final String QWEATHER_NOW_URL = "https://devapi.qweather.com/v7/weather/now";

    @Value("${travel.tools.amap-key:}")
    private String amapKey;

    @Value("${travel.tools.qweather-key:}")
    private String qweatherKey;

    @Value("${travel.tools.api-key-file:}")
    private String apiKeyFile;

    @Override
    public String getName() {
        return "weather";
    }

    @Override
    public String getDescription() {
        return "根据经纬度查询指定地点的实时天气，包含温度、天气状况、风向、湿度";
    }

    @Override
    public JsonNode getParametersSchema() {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("lng")
                .put("type", "number")
                .put("description", "经度");
        properties.putObject("lat")
                .put("type", "number")
                .put("description", "纬度");
        schema.put("required", objectMapper.createArrayNode().add("lng").add("lat"));
        return schema;
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        try {
            double lng = requireDouble(params, "lng");
            double lat = requireDouble(params, "lat");

            String result;
            try {
                String key = getQWeatherKey();
                if (!isBlank(key)) {
                    result = qWeatherNow(lng, lat, key);
                    return ToolResult.success(result);
                }
            } catch (RuntimeException ignored) {
                // 和风天气不可用，回退到高德
            }
            result = amapWeather(lng, lat);
            return ToolResult.success(result);
        } catch (Exception e) {
            return ToolResult.error(e.getMessage());
        }
    }

    private String qWeatherNow(double lng, double lat, String key) {
        String location = lng + "," + lat;
        String body = restTemplate.getForObject(UriComponentsBuilder.fromHttpUrl(QWEATHER_NOW_URL)
                .queryParam("location", location)
                .queryParam("key", key)
                .build().encode().toUri(), String.class);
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
        String body = restTemplate.getForObject(UriComponentsBuilder.fromHttpUrl(AMAP_WEATHER_URL)
                .queryParam("key", getAmapKey())
                .queryParam("city", adcode)
                .queryParam("extensions", "base")
                .queryParam("output", "JSON")
                .build().encode().toUri(), String.class);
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
        String body = restTemplate.getForObject(UriComponentsBuilder.fromHttpUrl(AMAP_REGEOCODE_URL)
                .queryParam("key", getAmapKey())
                .queryParam("location", location)
                .queryParam("extensions", "base")
                .queryParam("output", "JSON")
                .build().encode().toUri(), String.class);
        JsonNode root = readJson(body);
        ensureAmapSuccess(root, "高德逆地理编码失败");

        String adcode = text(root.path("regeocode").path("addressComponent"), "adcode");
        if (isBlank(adcode)) {
            throw new RuntimeException("未能根据经纬度解析城市编码");
        }
        return adcode;
    }

    private void ensureAmapSuccess(JsonNode root, String message) {
        if (!"1".equals(root.path("status").asText())) {
            String info = root.path("info").asText();
            String infocode = root.path("infocode").asText();
            throw new RuntimeException(message + ": " + info + "(" + infocode + ")");
        }
    }

    private String getAmapKey() {
        String key = firstNotBlank(amapKey, System.getenv("AMAP_API_KEY"), readLocalKey("高德地图", apiKeyFile));
        if (isBlank(key)) {
            throw new RuntimeException("未配置高德地图API Key，请设置 AMAP_API_KEY 或 travel.tools.amap-key");
        }
        return key;
    }

    private String getQWeatherKey() {
        return firstNotBlank(qweatherKey, System.getenv("QWEATHER_API_KEY"), readLocalKey("和风天气", apiKeyFile));
    }
}
