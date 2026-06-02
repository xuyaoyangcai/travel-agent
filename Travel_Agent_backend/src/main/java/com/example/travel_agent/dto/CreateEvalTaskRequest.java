package com.example.travel_agent.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateEvalTaskRequest {
    private String name;
    private String agentVersion;
    private Long datasetId;
    private Map<String, Boolean> metrics;
    private Map<String, String> config;
    private Long createdBy;
}
