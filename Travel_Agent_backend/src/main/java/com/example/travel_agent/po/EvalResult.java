package com.example.travel_agent.po;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.util.Date;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "eval_results")
public class EvalResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eval_task_id", nullable = false)
    private Long evalTaskId;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "output_plan", columnDefinition = "TEXT")
    private String outputPlan;

    @Column(name = "success")
    private Boolean success;

    @Column(name = "response_time")
    private Float responseTime;

    @Column(name = "token_usage")
    private Integer tokenUsage;

    @Column(name = "ragas_faithfulness")
    private Float ragasFaithfulness;

    @Column(name = "ragas_relevancy")
    private Float ragasRelevancy;

    /** JSON 数组：思考轨迹步骤，如 [{"type":"thought","content":"..."}] */
    @Column(name = "trace_json", columnDefinition = "TEXT")
    private String traceJson;

    /** Ragas 扣分说明或评测器给出的文字反馈 */
    @Column(name = "ragas_feedback", columnDefinition = "TEXT")
    private String ragasFeedback;

    @Column(name = "created_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdTime;

    @PrePersist
    protected void onCreate() {
        createdTime = new Date();
    }
}
