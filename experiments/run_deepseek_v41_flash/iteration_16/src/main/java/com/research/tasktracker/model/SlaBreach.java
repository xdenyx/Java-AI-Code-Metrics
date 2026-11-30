package com.research.tasktracker.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "sla_breaches")
public class SlaBreach {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "policy_id")
    private Long policyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "breach_type", nullable = false, length = 20)
    private SlaBreachType breachType;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_priority", length = 20)
    private TaskPriority previousPriority;

    @Enumerated(EnumType.STRING)
    @Column(name = "escalated_priority", length = 20)
    private TaskPriority escalatedPriority;

    @Column(name = "reassigned_to")
    private String reassignedTo;

    public SlaBreach() {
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
