package com.example.travel_agent.repository;

import com.example.travel_agent.po.ConversationKnowledge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationKnowledgeRepository extends JpaRepository<ConversationKnowledge, Long> {
    List<ConversationKnowledge> findByUserIdAndSessionId(Integer userId, String sessionId);

    List<ConversationKnowledge> findByKnowledgeId(Long knowledgeId);
}
