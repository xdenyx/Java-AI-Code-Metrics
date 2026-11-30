package com.research.tasktracker.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "sla_policies",
        uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "priority"})
)
public class SlaPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskPriority priority;

    @Column(nullable = false)
    private Integer startWithinHours;

    @Column(nullable = false)
    private Integer resolveWithinHours;

    @Column(nullable = false)
    private boolean autoEscalatePriority = true;

    @Column(nullable = false)
    private boolean reassignToOwner = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public SlaPolicy() {
    }

    public SlaPolicy(
            Project project,
            TaskPriority priority,
            Integer startWithinHours,
            Integer resolveWithinHours,
            boolean autoEscalatePriority,
            boolean reassignToOwner) {
        this.project = project;
        this.priority = priority;
        this.startWithinHours = startWithinHours;
        this.resolveWithinHours = resolveWithinHours;
        this.autoEscalatePriority = autoEscalatePriority;
        this.reassignToOwner = reassignToOwner;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public Integer getStartWithinHours() {
        return startWithinHours;
    }

    public void setStartWithinHours(Integer startWithinHours) {
        this.startWithinHours = startWithinHours;
    }

    public Integer getResolveWithinHours() {
        return resolveWithinHours;
    }

    public void setResolveWithinHours(Integer resolveWithinHours) {
        this.resolveWithinHours = resolveWithinHours;
    }

    public boolean isAutoEscalatePriority() {
        return autoEscalatePriority;
    }

    public void setAutoEscalatePriority(boolean autoEscalatePriority) {
        this.autoEscalatePriority = autoEscalatePriority;
    }

    public boolean isReassignToOwner() {
        return reassignToOwner;
    }

    public void setReassignToOwner(boolean reassignToOwner) {
        this.reassignToOwner = reassignToOwner;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
