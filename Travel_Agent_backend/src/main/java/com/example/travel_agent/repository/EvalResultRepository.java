package com.example.travel_agent.repository;

import com.example.travel_agent.po.EvalResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvalResultRepository extends JpaRepository<EvalResult, Long> {
    List<EvalResult> findByEvalTaskId(Long evalTaskId);
    void deleteByEvalTaskId(Long evalTaskId);
}
