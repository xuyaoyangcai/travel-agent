package com.example.travel_agent.service.tool;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 工具元数据
 * 用于ReAct推理时向LLM描述可用工具
 */
public class ToolMetadata {

    private final String name;
    private final String description;
    private final JsonNode parameters;

    public ToolMetadata(String name, String description, JsonNode parameters) {
        this.name = name;
        this.description = description;
        this.parameters = parameters;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public JsonNode getParameters() {
        return parameters;
    }
}
