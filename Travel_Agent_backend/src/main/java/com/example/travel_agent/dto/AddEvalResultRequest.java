package com.example.travel_agent.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AddEvalResultRequest {
    private Long evalTaskId;
    private Long caseId;
    private String outputPlan;
    private Boolean success;
    private Float responseTime;
    private Integer tokenUsage;
    private Float ragasFaithfulness;
    private Float ragasRelevancy;

    /** JSON 字符串，结构与 EvalResult.traceJson 一致 */
    private String traceJson;

    private String ragasFeedback;
}
