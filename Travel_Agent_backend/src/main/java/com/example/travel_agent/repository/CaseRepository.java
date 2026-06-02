package com.example.travel_agent.repository;

import com.example.travel_agent.po.EvaluationCase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CaseRepository extends JpaRepository<EvaluationCase, Integer> {
    // 按照数据集ID查询所有测试用例
    List<EvaluationCase> findByDatasetId(Integer datasetId);
}
