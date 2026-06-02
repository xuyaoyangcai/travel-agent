package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class SessionKnowledgeRequest {
    @JsonProperty("knowledge_ids")
    private List<Long> knowledgeIds;

    public List<Long> getKnowledgeIds() {
        return knowledgeIds;
    }

    public void setKnowledgeIds(List<Long> knowledgeIds) {
        this.knowledgeIds = knowledgeIds;
    }
}
