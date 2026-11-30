package com.research.tasktracker.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "recurring_task_templates")
public class RecurringTaskTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false)
    private String name;

    @Column(name = "task_title", nullable = false)
    private String taskTitle;

    @Column(name = "task_description", length = 2000)
    private String taskDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "recurrence_pattern", nullable = false)
    private RecurrencePattern recurrencePattern;

    @Column(name = "recurrence_interval", nullable = false)
    private int recurrenceInterval = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Column(name = "assignee_email")
    private String assigneeEmail;

    @Column(name = "estimated_hours")
    private Double estimatedHours = 0.0;

    @Column(name = "due_in_days", nullable = false)
    private int dueInDays = 0;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "next_run_date", nullable = false)
    private LocalDate nextRunDate;

    @Column(name = "last_run_at")
    private LocalDateTime lastRunAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "recurring_template_checklist", joinColumns = @JoinColumn(name = "template_id"))
    @Column(name = "item", nullable = false)
    private List<String> checklist = new ArrayList<String>();

    @ManyToMany
    @JoinTable(
            name = "recurring_template_labels",
            joinColumns = @JoinColumn(name = "template_id"),
            inverseJoinColumns = @JoinColumn(name = "label_id")
    )
    private Set<Label> labels = new LinkedHashSet<Label>();

    @OneToMany(mappedBy = "recurringTemplate")
    private List<Task> tasks = new ArrayList<Task>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public RecurringTaskTemplate() {
    }

    public RecurringTaskTemplate(Project project, String name, String taskTitle, String taskDescription,
                                 RecurrencePattern recurrencePattern, int recurrenceInterval,
                                 TaskPriority priority, String assigneeEmail, Double estimatedHours,
                                 int dueInDays, boolean active, LocalDate nextRunDate) {
        this.project = project;
        this.name = name;
        this.taskTitle = taskTitle != null ? taskTitle : name;
        this.taskDescription = taskDescription;
        this.recurrencePattern = recurrencePattern;
        this.recurrenceInterval = recurrenceInterval > 0 ? recurrenceInterval : 1;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.assigneeEmail = assigneeEmail;
        this.estimatedHours = estimatedHours != null ? estimatedHours : 0.0;
        this.dueInDays = Math.max(0, dueInDays);
        this.active = active;
        this.nextRunDate = nextRunDate != null ? nextRunDate : LocalDate.now();
    }

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.createdAt;
        }
        if (this.nextRunDate == null) {
            this.nextRunDate = LocalDate.now();
        }
    }

    @PreUpdate
    public void onPreUpdate() {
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public RecurrencePattern getRecurrencePattern() {
        return recurrencePattern;
    }

    public void setRecurrencePattern(RecurrencePattern recurrencePattern) {
        this.recurrencePattern = recurrencePattern;
    }

    public int getRecurrenceInterval() {
        return recurrenceInterval;
    }

    public void setRecurrenceInterval(int recurrenceInterval) {
        this.recurrenceInterval = recurrenceInterval > 0 ? recurrenceInterval : 1;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public Double getEstimatedHours() {
        return estimatedHours != null ? estimatedHours : 0.0;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours != null ? estimatedHours : 0.0;
    }

    public int getDueInDays() {
        return dueInDays;
    }

    public void setDueInDays(int dueInDays) {
        this.dueInDays = Math.max(0, dueInDays);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }

    public LocalDateTime getLastRunAt() {
        return lastRunAt;
    }

    public void setLastRunAt(LocalDateTime lastRunAt) {
        this.lastRunAt = lastRunAt;
    }

    public List<String> getChecklist() {
        return checklist;
    }

    public void setChecklist(List<String> checklist) {
        this.checklist = checklist != null ? checklist : new ArrayList<String>();
    }

    public Set<Label> getLabels() {
        return labels;
    }

    public void setLabels(Set<Label> labels) {
        this.labels = labels != null ? labels : new LinkedHashSet<Label>();
    }

    public List<Task> getTasks() {
        return tasks;
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = tasks;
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
