package com.example.travel_agent.po;

import lombok.Data;
import javax.persistence.*;
import java.util.Date;

@Data
@Entity
@Table(name = "evaluation_cases")
public class EvaluationCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "case_id")
    private Integer caseId; // 用例ID

    @Column(name = "dataset_id", nullable = false)
    private Integer datasetId; // 所属数据集ID

    @Column(name = "input_query", nullable = false, columnDefinition = "TEXT")
    private String inputQuery; // 模拟用户输入

    @Column(name = "expected_destination")
    private String expectedDestination; // 预期目的地

    @Column(name = "expected_days")
    private Integer expectedDays; // 预期天数

    private String difficulty; // 难度等级

    @Column(name = "created_time")
    private Date createdTime; // 创建时间
}