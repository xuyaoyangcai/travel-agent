package com.example.travel_agent.repository;

import com.example.travel_agent.po.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    Optional<Conversation> findBySessionId(String sessionId);

    Page<Conversation> findByUserIdOrderByUpdatedTimeDesc(Integer userId, Pageable pageable);

    @Query("SELECT c FROM Conversation c WHERE c.userId = :userId AND (c.name LIKE CONCAT('%', :keyword, '%') OR c.sessionId LIKE CONCAT('%', :keyword, '%')) ORDER BY c.updatedTime DESC")
    Page<Conversation> searchByUser(@Param("userId") Integer userId, @Param("keyword") String keyword, Pageable pageable);

    void deleteBySessionId(String sessionId);

    @Query("SELECT c.sessionId FROM Conversation c WHERE c.userId = :userId")
    List<String> findSessionIdsByUserId(@Param("userId") Integer userId);
}
