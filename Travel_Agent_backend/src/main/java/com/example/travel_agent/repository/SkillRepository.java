package com.example.travel_agent.repository;

import com.example.travel_agent.po.Skill;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, Long> {
    @Query("SELECT s FROM Skill s WHERE s.isPublic = true OR s.createdBy = :userId ORDER BY s.createdTime DESC")
    Page<Skill> findAccessibleByUser(@Param("userId") Integer userId, Pageable pageable);

    Page<Skill> findByCreatedByOrderByCreatedTimeDesc(Integer userId, Pageable pageable);
}
