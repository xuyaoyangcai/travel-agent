package com.example.travel_agent.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "travel.agents")
public class AgentManagerService {
    private List<AgentInfo> list = new ArrayList<>();

    public List<AgentInfo> getList() {
        return list;
    }

    public void setList(List<AgentInfo> list) {
        this.list = list;
    }

    public List<Map<String, String>> getAvailableAgents() {
        List<Map<String, String>> result = new ArrayList<>();
        if (list != null) {
            for (AgentInfo info : list) {
                Map<String, String> item = new LinkedHashMap<>();
                item.put("id", info.getId());
                item.put("name", info.getName());
                item.put("model", info.getModel());
                result.add(item);
            }
        }
        return result;
    }

    public static class AgentInfo {
        private String id;
        private String name;
        private String model;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
    }
}
