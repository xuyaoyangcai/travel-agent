package com.example.travel_agent.service;

import com.example.travel_agent.po.ToolConfig;

import java.util.List;

public interface ToolConfigService {
    List<ToolConfig> getAllTools();

    List<ToolConfig> getAllTools(Integer userId);

    ToolConfig getToolByToolName(String toolName);

    ToolConfig createTool(ToolConfig toolConfig);

    ToolConfig updateTool(Long id, ToolConfig toolConfig, Integer userId);

    ToolConfig toggleTool(Long id, Integer userId);

    void deleteTool(Long id, Integer userId);

    void initBuiltinTools();
}
