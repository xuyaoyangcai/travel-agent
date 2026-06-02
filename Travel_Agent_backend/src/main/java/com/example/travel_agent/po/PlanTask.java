package com.example.travel_agent.po;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.util.Date;

@Entity
@Table(name = "plan_tasks")
public class PlanTask {
    @Id
    @Column(name = "task_id", length = 50)
    private String taskId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "session_id", length = 50)
    private String sessionId;

    @Lob
    @Column(name = "input_query", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String inputQuery;

    @Lob
    @Column(name = "final_plan", columnDefinition = "MEDIUMTEXT")
    private String finalPlan;

    @Lob
    @Column(name = "intent_json", columnDefinition = "MEDIUMTEXT")
    private String intentJson;

    @Column(name = "total_steps")
    private Integer totalSteps;

    @Column(name = "total_tokens")
    private Integer totalTokens;

    @Column(name = "status", length = 20)
    private String status;

    @Lob
    @Column(name = "error_message", columnDefinition = "MEDIUMTEXT")
    private String errorMessage;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "created_time")
    private Date createdTime;

    @Column(name = "conversation_name", length = 200)
    private String conversationName;

    @Column(name = "shared_knowledge_ids", length = 500)
    private String sharedKnowledgeIds;

    @Column(name = "rag_enabled")
    private Boolean ragEnabled;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "completed_time")
    private Date completedTime;

    @PrePersist
    public void prePersist() {
        if (createdTime == null) {
            createdTime = new Date();
        }
        if (status == null) {
            status = "pending";
        }
        if (totalSteps == null) {
            totalSteps = 0;
        }
        if (totalTokens == null) {
            totalTokens = 0;
        }
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getInputQuery() {
        return inputQuery;
    }

    public void setInputQuery(String inputQuery) {
        this.inputQuery = inputQuery;
    }

    public String getFinalPlan() {
        return finalPlan;
    }

    public void setFinalPlan(String finalPlan) {
        this.finalPlan = finalPlan;
    }

    public String getIntentJson() {
        return intentJson;
    }

    public void setIntentJson(String intentJson) {
        this.intentJson = intentJson;
    }

    public Integer getTotalSteps() {
        return totalSteps;
    }

    public void setTotalSteps(Integer totalSteps) {
        this.totalSteps = totalSteps;
    }

    public Integer getTotalTokens() {
        return totalTokens;
    }

    public void setTotalTokens(Integer totalTokens) {
        this.totalTokens = totalTokens;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Date getCreatedTime() {
        return createdTime;
    }

    public void setCreatedTime(Date createdTime) {
        this.createdTime = createdTime;
    }

    public String getConversationName() { return conversationName; }
    public void setConversationName(String conversationName) { this.conversationName = conversationName; }
    public String getSharedKnowledgeIds() { return sharedKnowledgeIds; }
    public void setSharedKnowledgeIds(String sharedKnowledgeIds) { this.sharedKnowledgeIds = sharedKnowledgeIds; }
    public Boolean getRagEnabled() { return ragEnabled; }
    public void setRagEnabled(Boolean ragEnabled) { this.ragEnabled = ragEnabled; }
    public Date getCompletedTime() {
        return completedTime;
    }

    public void setCompletedTime(Date completedTime) {
        this.completedTime = completedTime;
    }
}
