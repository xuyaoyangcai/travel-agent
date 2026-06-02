package com.example.travel_agent.repository;

import com.example.travel_agent.po.PlanSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanSkillRepository extends JpaRepository<PlanSkill, Long> {
    List<PlanSkill> findByTaskId(String taskId);

    List<PlanSkill> findBySkillId(Long skillId);

    void deleteByTaskIdAndSkillId(String taskId, Long skillId);

    void deleteByTaskId(String taskId);
}
