package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class AgentPlanRequest {
    private String query;

    @JsonProperty("session_id")
    private String sessionId;

    @JsonProperty("skill_ids")
    private List<Long> skillIds;

    @JsonProperty("knowledge_ids")
    private List<Long> knowledgeIds;

    @JsonProperty("rag_enabled")
    private Boolean ragEnabled;

    @JsonProperty("agent_version")
    private String agentVersion;

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public List<Long> getSkillIds() {
        return skillIds;
    }

    public void setSkillIds(List<Long> skillIds) {
        this.skillIds = skillIds;
    }

    public List<Long> getKnowledgeIds() {
        return knowledgeIds;
    }

    public void setKnowledgeIds(List<Long> knowledgeIds) {
        this.knowledgeIds = knowledgeIds;
    }

    public Boolean getRagEnabled() {
        return ragEnabled;
    }

    public void setRagEnabled(Boolean ragEnabled) {
        this.ragEnabled = ragEnabled;
    }

    public String getAgentVersion() {
        return agentVersion;
    }

    public void setAgentVersion(String agentVersion) {
        this.agentVersion = agentVersion;
    }
}
