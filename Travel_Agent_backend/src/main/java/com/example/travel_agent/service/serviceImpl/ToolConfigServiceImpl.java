package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.ToolConfig;
import com.example.travel_agent.po.ToolUserPreference;
import com.example.travel_agent.repository.ToolConfigRepository;
import com.example.travel_agent.repository.ToolUserPreferenceRepository;
import com.example.travel_agent.service.ToolConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ToolConfigServiceImpl implements ToolConfigService {

    private final ToolConfigRepository toolConfigRepository;
    private final ToolUserPreferenceRepository preferenceRepository;

    @Autowired
    public ToolConfigServiceImpl(ToolConfigRepository toolConfigRepository,
                                 ToolUserPreferenceRepository preferenceRepository) {
        this.toolConfigRepository = toolConfigRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Override
    public List<ToolConfig> getAllTools() {
        return getAllTools(null);
    }

    @Override
    public List<ToolConfig> getAllTools(Integer userId) {
        List<ToolConfig> configs = toolConfigRepository.findByOrderByIsBuiltinDescToolNameAsc();
        Map<String, Boolean> userPrefs = new HashMap<String, Boolean>();
        if (userId != null) {
            for (ToolUserPreference pref : preferenceRepository.findByUserId(userId)) {
                userPrefs.put(pref.getToolName(), pref.getEnabled());
            }
        }

        List<ToolConfig> result = new ArrayList<ToolConfig>();
        for (ToolConfig config : configs) {
            ToolConfig copy = copyOf(config);
            Boolean preferred = userPrefs.get(config.getToolName());
            copy.setEnabled(preferred != null ? preferred : defaultEnabled(config));
            result.add(copy);
        }
        return result;
    }

    @Override
    public ToolConfig getToolByToolName(String toolName) {
        if (toolName == null || toolName.trim().isEmpty()) {
            throw new RuntimeException("工具名称不能为空");
        }
        return toolConfigRepository.findByToolName(toolName.trim())
                .orElseThrow(() -> new RuntimeException("工具不存在: " + toolName));
    }

    @Override
    @Transactional
    public ToolConfig createTool(ToolConfig toolConfig) {
        if (toolConfig == null) {
            throw new RuntimeException("工具配置不能为空");
        }
        if (toolConfig.getToolName() == null || toolConfig.getToolName().trim().isEmpty()) {
            throw new RuntimeException("工具名称不能为空");
        }
        if (toolConfig.getDisplayName() == null || toolConfig.getDisplayName().trim().isEmpty()) {
            throw new RuntimeException("工具显示名称不能为空");
        }
        if (toolConfig.getApiType() == null || toolConfig.getApiType().trim().isEmpty()) {
            throw new RuntimeException("工具类型不能为空");
        }

        String name = toolConfig.getToolName().trim();
        if (toolConfigRepository.findByToolName(name).isPresent()) {
            throw new RuntimeException("工具名称已存在: " + name);
        }

        toolConfig.setIsBuiltin(false);
        toolConfig.setEnabled(true);
        return toolConfigRepository.save(toolConfig);
    }

    @Override
    @Transactional
    public ToolConfig updateTool(Long id, ToolConfig toolConfig, Integer userId) {
        if (id == null) {
            throw new RuntimeException("工具ID不能为空");
        }
        ToolConfig existing = toolConfigRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("工具不存在"));

        if (toolConfig.getDisplayName() != null) {
            existing.setDisplayName(toolConfig.getDisplayName());
        }
        if (toolConfig.getDescription() != null) {
            existing.setDescription(toolConfig.getDescription());
        }
        if (toolConfig.getEndpoint() != null) {
            existing.setEndpoint(toolConfig.getEndpoint());
        }
        if (toolConfig.getParamsSchema() != null) {
            existing.setParamsSchema(toolConfig.getParamsSchema());
        }
        if (toolConfig.getHeadersSchema() != null) {
            existing.setHeadersSchema(toolConfig.getHeadersSchema());
        }

        return toolConfigRepository.save(existing);
    }

    @Override
    @Transactional
    public ToolConfig toggleTool(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("工具ID不能为空");
        }
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        ToolConfig existing = toolConfigRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("工具不存在"));
        ToolUserPreference pref = preferenceRepository.findByUserIdAndToolName(userId, existing.getToolName())
                .orElseGet(() -> {
                    ToolUserPreference created = new ToolUserPreference();
                    created.setUserId(userId);
                    created.setToolName(existing.getToolName());
                    created.setEnabled(defaultEnabled(existing));
                    return created;
                });
        pref.setEnabled(!Boolean.TRUE.equals(pref.getEnabled()));
        pref.setUpdatedTime(new Date());
        preferenceRepository.save(pref);

        ToolConfig copy = copyOf(existing);
        copy.setEnabled(pref.getEnabled());
        return copy;
    }

    @Override
    @Transactional
    public void deleteTool(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("工具ID不能为空");
        }
        ToolConfig existing = toolConfigRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("工具不存在"));
        if (existing.getIsBuiltin()) {
            throw new RuntimeException("内置工具不可删除");
        }
        toolConfigRepository.delete(existing);
    }

    @Override
    @Transactional
    public void initBuiltinTools() {
        createBuiltinIfNotExists("attractions", "景点搜索", "基于高德地图搜索目的地景点信息", "amap");
        createBuiltinIfNotExists("hotels", "酒店搜索", "基于高德地图搜索目的地酒店信息", "amap");
        createBuiltinIfNotExists("weather", "天气查询", "查询目的地实时天气（高德/和风）", "qweather");
    }

    private void createBuiltinIfNotExists(String toolName, String displayName, String description, String apiType) {
        if (!toolConfigRepository.findByToolName(toolName).isPresent()) {
            ToolConfig config = new ToolConfig();
            config.setToolName(toolName);
            config.setDisplayName(displayName);
            config.setDescription(description);
            config.setApiType(apiType);
            config.setIsBuiltin(true);
            config.setEnabled(true);
            toolConfigRepository.save(config);
        }
    }

    private Boolean defaultEnabled(ToolConfig config) {
        if (config != null && Boolean.TRUE.equals(config.getIsBuiltin())) {
            return true;
        }
        return config == null || config.getEnabled() == null ? true : config.getEnabled();
    }

    private ToolConfig copyOf(ToolConfig source) {
        ToolConfig copy = new ToolConfig();
        copy.setId(source.getId());
        copy.setToolName(source.getToolName());
        copy.setDisplayName(source.getDisplayName());
        copy.setDescription(source.getDescription());
        copy.setApiType(source.getApiType());
        copy.setEndpoint(source.getEndpoint());
        copy.setParamsSchema(source.getParamsSchema());
        copy.setHeadersSchema(source.getHeadersSchema());
        copy.setEnabled(source.getEnabled());
        copy.setIsBuiltin(source.getIsBuiltin());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedTime(source.getCreatedTime());
        return copy;
    }
}
