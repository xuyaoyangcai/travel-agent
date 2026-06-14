package com.example.travel_agent.service.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 高德地图美食搜索工具
 * 搜索指定城市的特色美食、餐厅
 */
@Component
public class AmapFoodTool extends BaseTool {

    private static final String AMAP_PLACE_URL = "https://restapi.amap.com/v3/place/text";
    private static final String FOOD_TYPE_CODE = "050000";

    @Value("${travel.tools.amap-key:}")
    private String amapKey;

    @Value("${travel.tools.api-key-file:}")
    private String apiKeyFile;

    @Override
    public String getName() {
        return "food";
    }

    @Override
    public String getDescription() {
        return "搜索指定城市的特色美食、餐厅，返回餐厅列表（名称、地址、电话、位置信息）";
    }

    @Override
    public JsonNode getParametersSchema() {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("city")
                .put("type", "string")
                .put("description", "城市名称，例如：北京、上海、成都");
        properties.putObject("keyword")
                .put("type", "string")
                .put("description", "可选，搜索关键词，例如：'火锅'、'川菜'、'老字号'，默认为'美食'");
        properties.putObject("adcode")
                .put("type", "string")
                .put("description", "可选，城市adcode编码，不提供则自动使用city名称搜索");
        schema.put("required", objectMapper.createArrayNode().add("city"));
        return schema;
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        try {
            String city = requireString(params, "city");
            String keyword = optionalString(params, "keyword", "美食");
            String adcode = optionalString(params, "adcode", null);

            String result = searchFood(city, adcode, keyword);
            return ToolResult.success(result);
        } catch (Exception e) {
            return ToolResult.error(e.getMessage());
        }
    }

    private String searchFood(String city, String adcode, String keyword) {
        String searchCity = isBlank(adcode) ? city : adcode;
        String body = requestAmap(searchCity, keyword, FOOD_TYPE_CODE);
        JsonNode root = readJson(body);
        ensureAmapSuccess(root, "高德美食搜索失败");

        JsonNode pois = root.path("pois");
        if (!pois.isArray() || pois.size() == 0) {
            body = requestAmap(searchCity, keyword, null);
            root = readJson(body);
            ensureAmapSuccess(root, "高德美食搜索失败");
            pois = root.path("pois");
        }

        List<Map<String, Object>> items = new ArrayList<>();
        if (pois.isArray()) {
            int limit = Math.min(pois.size(), 10);
            for (int i = 0; i < limit; i++) {
                JsonNode poi = pois.get(i);
                Map<String, Object> item = new java.util.LinkedHashMap<>();
                item.put("id", text(poi, "id"));
                item.put("name", text(poi, "name"));
                item.put("address", text(poi, "address"));
                item.put("phone", text(poi, "tel"));
                item.put("typecode", text(poi, "typecode"));
                item.put("pname", text(poi, "pname"));
                item.put("cityname", text(poi, "cityname"));
                item.put("adname", text(poi, "adname"));
                item.put("location", text(poi, "location"));
                item.put("tip", "真实数据来源: 高德地图");
                items.add(item);
            }
        }
        return toJson(items);
    }

    private String requestAmap(String city, String keyword, String typeCode) {
        String key = getAmapKey();
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(AMAP_PLACE_URL)
                .queryParam("key", key)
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
        return restTemplate.getForObject(builder.build().encode().toUri(), String.class);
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
}
