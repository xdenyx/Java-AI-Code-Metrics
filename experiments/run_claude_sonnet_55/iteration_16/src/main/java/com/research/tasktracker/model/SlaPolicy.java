package com.research.tasktracker.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "sla_policies",
        uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "task_priority"}))
public class SlaPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_priority", nullable = false)
    private TaskPriority priority;

    @Column(name = "start_within_minutes", nullable = false)
    private int startWithinMinutes;

    @Column(name = "resolve_within_minutes", nullable = false)
    private int resolveWithinMinutes;

    public SlaPolicy() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public int getStartWithinMinutes() {
        return startWithinMinutes;
    }

    public void setStartWithinMinutes(int startWithinMinutes) {
        this.startWithinMinutes = startWithinMinutes;
    }

    public int getResolveWithinMinutes() {
        return resolveWithinMinutes;
    }

    public void setResolveWithinMinutes(int resolveWithinMinutes) {
        this.resolveWithinMinutes = resolveWithinMinutes;
    }
}
