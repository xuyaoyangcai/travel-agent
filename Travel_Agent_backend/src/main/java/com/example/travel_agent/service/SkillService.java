package com.example.travel_agent.service;

import com.example.travel_agent.po.PlanSkill;
import com.example.travel_agent.po.Skill;

import java.util.List;
import java.util.Map;

public interface SkillService {
    Map<String, Object> getAccessibleSkills(Integer userId, int page, int size);

    Skill getSkill(Long id, Integer userId);

    Skill createSkill(Skill skill);

    Skill updateSkill(Long id, Skill skill, Integer userId);

    void deleteSkill(Long id, Integer userId);

    PlanSkill attachSkill(String taskId, Long skillId, Integer userId);

    void detachSkill(String taskId, Long skillId);

    List<Long> getSessionSkillIds(String sessionId, Integer userId);

    List<Long> saveSessionSkillIds(String sessionId, List<Long> skillIds, Integer userId);

    List<Skill> getSkillsByTaskId(String taskId);

    String buildSkillPrompt(String taskId);
}
