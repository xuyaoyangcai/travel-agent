package com.example.travel_agent.service;

import java.util.Map;

public interface TravelToolService {
    Object callTool(String toolName, Map<String, Object> params);

    Object callTool(String toolName, Map<String, Object> params, Integer userId);
}
