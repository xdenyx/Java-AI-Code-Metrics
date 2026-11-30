package com.research.tasktracker.dto;

import com.research.tasktracker.model.SlaBreachType;
import com.research.tasktracker.model.TaskPriority;

import java.time.LocalDateTime;

public class SlaBreachResponse {

    private Long id;
    private Long taskId;
    private Long projectId;
    private Long policyId;
    private SlaBreachType breachType;
    private LocalDateTime detectedAt;
    private TaskPriority previousPriority;
    private TaskPriority escalatedPriority;
    private String reassignedTo;

    public SlaBreachResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Long getPolicyId() {
        return policyId;
    }

    public void setPolicyId(Long policyId) {
        this.policyId = policyId;
    }

    public SlaBreachType getBreachType() {
        return breachType;
    }

    public void setBreachType(SlaBreachType breachType) {
        this.breachType = breachType;
    }

    public LocalDateTime getDetectedAt() {
        return detectedAt;
    }

    public void setDetectedAt(LocalDateTime detectedAt) {
        this.detectedAt = detectedAt;
    }

    public TaskPriority getPreviousPriority() {
        return previousPriority;
    }

    public void setPreviousPriority(TaskPriority previousPriority) {
        this.previousPriority = previousPriority;
    }

    public TaskPriority getEscalatedPriority() {
        return escalatedPriority;
    }

    public void setEscalatedPriority(TaskPriority escalatedPriority) {
        this.escalatedPriority = escalatedPriority;
    }

    public String getReassignedTo() {
        return reassignedTo;
    }

    public void setReassignedTo(String reassignedTo) {
        this.reassignedTo = reassignedTo;
    }
}
