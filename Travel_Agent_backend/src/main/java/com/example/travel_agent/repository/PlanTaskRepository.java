package com.example.travel_agent.repository;

import com.example.travel_agent.po.PlanTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanTaskRepository extends JpaRepository<PlanTask, String> {
    Page<PlanTask> findByUserIdOrderByCreatedTimeDesc(Integer userId, Pageable pageable);

    List<PlanTask> findByUserIdOrderByCreatedTimeDesc(Integer userId);

    List<PlanTask> findBySessionIdOrderByCreatedTimeAsc(String sessionId);

    List<PlanTask> findBySessionIdAndUserIdOrderByCreatedTimeAsc(String sessionId, Integer userId);
}
