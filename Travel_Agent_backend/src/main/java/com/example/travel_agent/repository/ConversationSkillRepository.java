package com.example.travel_agent.repository;

import com.example.travel_agent.po.ConversationSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationSkillRepository extends JpaRepository<ConversationSkill, Long> {
    List<ConversationSkill> findByUserIdAndSessionId(Integer userId, String sessionId);

    List<ConversationSkill> findBySkillId(Long skillId);

    void deleteByUserIdAndSessionId(Integer userId, String sessionId);
}
