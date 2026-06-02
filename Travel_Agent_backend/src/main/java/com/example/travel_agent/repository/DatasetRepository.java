package com.example.travel_agent.repository;

import com.example.travel_agent.po.EvaluationDataset;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DatasetRepository extends JpaRepository<EvaluationDataset, Integer> {
    // 按照创建者ID查询列表的方法
    List<EvaluationDataset> findByCreatedBy(Long createdBy);
}