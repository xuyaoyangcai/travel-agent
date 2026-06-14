package com.example.travel_agent.service.tool;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/**
 * 通用工具接口
 * 所有工具必须实现该接口，提供统一方法签名
 */
public interface Tool {

    /**
     * 获取工具唯一标识名称
     */
    String getName();

    /**
     * 获取工具功能描述（给LLM阅读）
     */
    String getDescription();

    /**
     * 获取参数JSON Schema定义
     * 描述每个参数的类型、是否必填、说明
     */
    JsonNode getParametersSchema();

    /**
     * 执行工具调用
     * @param params 调用参数
     * @return 执行结果
     */
    ToolResult execute(Map<String, Object> params);
}
