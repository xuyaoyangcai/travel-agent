package com.example.travel_agent.po;

import lombok.Data;
import javax.persistence.*; // 如果你们用的是 Jakarta EE，这里是 jakarta.persistence.*
import java.util.Date;

@Data
@Entity
@Table(name = "evaluation_datasets")
public class EvaluationDataset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dataset_id")
    private Integer datasetId; // 数据集ID

    @Column(nullable = false)
    private String name; // 数据集名称

    private String description; // 描述

    @Column(name = "case_count")
    private Integer caseCount; // 用例数量

    @Column(name = "created_by", nullable = false)
    private Long createdBy; // 创建者用户ID

    @Column(name = "created_time")
    private Date createdTime; // 创建时间

    @Column(name = "updated_time")
    private Date updatedTime; // 更新时间
}