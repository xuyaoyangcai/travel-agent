package com.example.travel_agent.repository;

import com.example.travel_agent.po.KnowledgeItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgeItemRepository extends JpaRepository<KnowledgeItem, Long> {
    Page<KnowledgeItem> findByUserIdOrderByCreatedTimeDesc(Integer userId, Pageable pageable);

    @Query("SELECT k FROM KnowledgeItem k WHERE k.userId = :userId AND (k.title LIKE CONCAT('%', :keyword, '%') OR k.category LIKE CONCAT('%', :keyword, '%')) AND (:sourceType IS NULL OR k.sourceType = :sourceType) ORDER BY k.createdTime DESC")
    Page<KnowledgeItem> searchByUser(@Param("userId") Integer userId, @Param("keyword") String keyword, @Param("sourceType") String sourceType, Pageable pageable);

    List<KnowledgeItem> findBySourceSessionId(String sessionId);

    @Query("SELECT k FROM KnowledgeItem k WHERE k.userId = :userId")
    List<KnowledgeItem> findAllByUserId(@Param("userId") Integer userId);

    @Query("SELECT k FROM KnowledgeItem k WHERE k.userId = :userId AND (:sourceType IS NULL OR k.sourceType = :sourceType) ORDER BY k.createdTime DESC")
    Page<KnowledgeItem> findByUserIdAndSourceType(@Param("userId") Integer userId, @Param("sourceType") String sourceType, Pageable pageable);

    @Query("SELECT k FROM KnowledgeItem k WHERE k.userId = :userId AND k.sourceUrl = :sourceUrl")
    List<KnowledgeItem> findByUserIdAndSourceUrl(@Param("userId") Integer userId, @Param("sourceUrl") String sourceUrl);

    @Query("SELECT k FROM KnowledgeItem k WHERE k.sourceType = 'EXTERNAL_CRAWL'")
    List<KnowledgeItem> findAllExternalCrawl();
}
