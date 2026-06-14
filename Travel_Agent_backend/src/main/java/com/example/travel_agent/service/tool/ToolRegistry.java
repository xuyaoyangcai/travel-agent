package com.example.travel_agent.service.tool;

import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具注册表
 * 自动注册所有Tool实现，提供按名称查询和列出所有工具的能力
 */
@Service
public class ToolRegistry {

    private final Map<String, Tool> tools = new ConcurrentHashMap<>();
    private final List<Tool> toolList;

    /**
     * 构造函数通过Spring注入所有Tool实现
     */
    public ToolRegistry(List<Tool> toolList) {
        this.toolList = toolList;
    }

    @PostConstruct
    public void init() {
        for (Tool tool : toolList) {
            tools.put(tool.getName().toLowerCase(), tool);
        }
    }

    /**
     * 根据名称获取工具
     */
    public Tool getTool(String name) {
        if (name == null) {
            return null;
        }
        return tools.get(name.toLowerCase().trim());
    }

    /**
     * 获取所有启用工具的元数据列表
     * 供ReAct推理使用
     */
    public List<ToolMetadata> listEnabledTools() {
        List<ToolMetadata> result = new ArrayList<>();
        for (Tool tool : tools.values()) {
            result.add(new ToolMetadata(
                    tool.getName(),
                    tool.getDescription(),
                    tool.getParametersSchema()
            ));
        }
        return result;
    }

    /**
     * 获取所有已注册工具
     */
    public List<Tool> getAllTools() {
        return new ArrayList<>(tools.values());
    }

    /**
     * 检查工具是否存在
     */
    public boolean hasTool(String name) {
        return getTool(name) != null;
    }
}
