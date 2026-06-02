package com.example.travel_agent.repository;

import com.example.travel_agent.po.PlanTrace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlanTraceRepository extends JpaRepository<PlanTrace, String> {
    Optional<PlanTrace> findFirstByTaskIdOrderByCreatedTimeDesc(String taskId);

    void deleteByTaskId(String taskId);
}
