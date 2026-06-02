package com.example.travel_agent.repository;

import com.example.travel_agent.po.EvalTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvalTaskRepository extends JpaRepository<EvalTask, Long>, JpaSpecificationExecutor<EvalTask> {
    List<EvalTask> findByCreatedBy(Long createdBy);
}
