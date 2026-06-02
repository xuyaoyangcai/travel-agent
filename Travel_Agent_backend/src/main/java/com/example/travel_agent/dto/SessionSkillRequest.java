package com.example.travel_agent.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class SessionSkillRequest {
    @JsonProperty("skill_ids")
    private List<Long> skillIds;

    public List<Long> getSkillIds() {
        return skillIds;
    }

    public void setSkillIds(List<Long> skillIds) {
        this.skillIds = skillIds;
    }
}
