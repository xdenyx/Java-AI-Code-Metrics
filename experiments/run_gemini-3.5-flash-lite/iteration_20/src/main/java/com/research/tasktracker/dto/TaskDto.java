package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class TaskDto {

    private Long id;
    private Long projectId;
    private Long sprintId;
    private Long parentTaskId;
    private List<TaskDto> subtasks;
    private Set<Long> blockerIds;
    private Set<LabelDto> labels;

    @NotBlank(message = "Task title is required")
    private String title;

    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private String assigneeEmail;
    private boolean overdue;
    private Double estimatedHours;
    private double totalLoggedHours;

    public TaskDto() {
    }

    public TaskDto(Long id, Long projectId, Long sprintId, Long parentTaskId, List<TaskDto> subtasks, Set<Long> blockerIds, Set<LabelDto> labels, String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, String assigneeEmail, boolean overdue, Double estimatedHours, double totalLoggedHours) {
        this.id = id;
        this.projectId = projectId;
        this.sprintId = sprintId;
        this.parentTaskId = parentTaskId;
        this.subtasks = subtasks;
        this.blockerIds = blockerIds;
        this.labels = labels;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
        this.assigneeEmail = assigneeEmail;
        this.overdue = overdue;
        this.estimatedHours = estimatedHours;
        this.totalLoggedHours = totalLoggedHours;
    }

    public static TaskDto fromEntity(com.research.tasktracker.model.Task task) {
        Long pId = task.getProject() != null ? task.getProject().getId() : null;
        Long sId = task.getSprint() != null ? task.getSprint().getId() : null;
        Long parentId = task.getParentTask() != null ? task.getParentTask().getId() : null;
        List<TaskDto> subTaskDtos = null;
        if (task.getSubtasks() != null && !task.getSubtasks().isEmpty()) {
            subTaskDtos = task.getSubtasks().stream()
                    .map(TaskDto::fromEntity)
                    .collect(Collectors.toList());
        }
        Set<Long> bIds = null;
        if (task.getBlockers() != null && !task.getBlockers().isEmpty()) {
            bIds = task.getBlockers().stream()
                    .map(com.research.tasktracker.model.Task::getId)
                    .collect(Collectors.toSet());
        }
        Set<LabelDto> labelDtos = null;
        if (task.getLabels() != null && !task.getLabels().isEmpty()) {
            labelDtos = task.getLabels().stream()
                    .map(LabelDto::fromEntity)
                    .collect(Collectors.toSet());
        }
        return new TaskDto(
                task.getId(),
                pId,
                sId,
                parentId,
                subTaskDtos,
                bIds,
                labelDtos,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.getAssigneeEmail(),
                task.isOverdue(),
                task.getEstimatedHours(),
                task.getTotalLoggedHours()
        );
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

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public List<TaskDto> getSubtasks() {
        return subtasks;
    }

    public void setSubtasks(List<TaskDto> subtasks) {
        this.subtasks = subtasks;
    }

    public Set<Long> getBlockerIds() {
        return blockerIds;
    }

    public void setBlockerIds(Set<Long> blockerIds) {
        this.blockerIds = blockerIds;
    }

    public Set<LabelDto> getLabels() {
        return labels;
    }

    public void setLabels(Set<LabelDto> labels) {
        this.labels = labels;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getAssigneeEmail() {
        return assigneeEmail;
    }

    public void setAssigneeEmail(String assigneeEmail) {
        this.assigneeEmail = assigneeEmail;
    }

    public boolean isOverdue() {
        return overdue;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }
}
