package com.example.travel_agent.po;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.util.Date;
import java.util.Map;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "eval_tasks")
public class EvalTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "agent_version", nullable = false)
    private String agentVersion;

    @Column(name = "dataset_id", nullable = false)
    private Long datasetId;

    @Column(name = "metrics", columnDefinition = "JSON")
    private String metrics;

    @Column(name = "config", columnDefinition = "JSON")
    private String config;

    @Column(name = "total_cases")
    private Integer totalCases;

    @Column(name = "completed_cases")
    private Integer completedCases;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "status")
    private String status;

    @Column(name = "created_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdTime;

    @Column(name = "started_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date startedTime;

    @Column(name = "finished_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date finishedTime;

    @PrePersist
    protected void onCreate() {
        createdTime = new Date();
        if (status == null) {
            status = "pending";
        }
        if (totalCases == null) {
            totalCases = 0;
        }
        if (completedCases == null) {
            completedCases = 0;
        }
    }
}
