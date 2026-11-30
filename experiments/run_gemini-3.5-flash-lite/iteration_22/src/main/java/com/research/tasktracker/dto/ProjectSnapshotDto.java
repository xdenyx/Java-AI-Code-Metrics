package com.research.tasktracker.dto;

import com.research.tasktracker.model.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class ProjectSnapshotDto {

    @NotBlank(message = "Project name is required")
    private String name;
    private String description;
    private LocalDateTime createdAt;
    private List<LabelSnapshotDto> labels;
    private List<SprintSnapshotDto> sprints;
    private List<TaskSnapshotDto> tasks;

    public ProjectSnapshotDto() {
    }

    public ProjectSnapshotDto(String name, String description, LocalDateTime createdAt,
                              List<LabelSnapshotDto> labels, List<SprintSnapshotDto> sprints, List<TaskSnapshotDto> tasks) {
        this.name = name;
        this.description = description;
        this.createdAt = createdAt;
        this.labels = labels;
        this.sprints = sprints;
        this.tasks = tasks;
    }

    public static ProjectSnapshotDto fromEntity(Project project) {
        List<LabelSnapshotDto> labelDtos = project.getLabels() != null ?
                project.getLabels().stream().map(LabelSnapshotDto::fromEntity).collect(Collectors.toList()) : null;

        List<SprintSnapshotDto> sprintDtos = project.getSprints() != null ?
                project.getSprints().stream().map(SprintSnapshotDto::fromEntity).collect(Collectors.toList()) : null;

        List<TaskSnapshotDto> taskDtos = project.getTasks() != null ?
                project.getTasks().stream().filter(t -> t.getParentTask() == null).map(TaskSnapshotDto::fromEntity).collect(Collectors.toList()) : null;

        return new ProjectSnapshotDto(
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                labelDtos,
                sprintDtos,
                taskDtos
        );
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<LabelSnapshotDto> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelSnapshotDto> labels) {
        this.labels = labels;
    }

    public List<SprintSnapshotDto> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintSnapshotDto> sprints) {
        this.sprints = sprints;
    }

    public List<TaskSnapshotDto> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskSnapshotDto> tasks) {
        this.tasks = tasks;
    }

    public static class LabelSnapshotDto {
        private String name;
        private String hexColor;

        public LabelSnapshotDto() {}
        public LabelSnapshotDto(String name, String hexColor) {
            this.name = name;
            this.hexColor = hexColor;
        }

        public static LabelSnapshotDto fromEntity(Label label) {
            return new LabelSnapshotDto(label.getName(), label.getHexColor());
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getHexColor() { return hexColor; }
        public void setHexColor(String hexColor) { this.hexColor = hexColor; }
    }

    public static class SprintSnapshotDto {
        private String name;
        private String description;
        private SprintStatus status;
        private LocalDate startDate;
        private LocalDate endDate;

        public SprintSnapshotDto() {}
        public SprintSnapshotDto(String name, String description, SprintStatus status, LocalDate startDate, LocalDate endDate) {
            this.name = name;
            this.description = description;
            this.status = status;
            this.startDate = startDate;
            this.endDate = endDate;
        }

        public static SprintSnapshotDto fromEntity(Sprint sprint) {
            return new SprintSnapshotDto(sprint.getName(), sprint.getDescription(), sprint.getStatus(), sprint.getStartDate(), sprint.getEndDate());
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public SprintStatus getStatus() { return status; }
        public void setStatus(SprintStatus status) { this.status = status; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    }

    public static class TaskSnapshotDto {
        private String title;
        private String description;
        private TaskStatus status;
        private TaskPriority priority;
        private LocalDate dueDate;
        private String assigneeEmail;
        private Double estimatedHours;
        private List<TaskCommentSnapshotDto> comments;
        private List<TaskSnapshotDto> subtasks;

        public TaskSnapshotDto() {}

        public static TaskSnapshotDto fromEntity(Task task) {
            TaskSnapshotDto dto = new TaskSnapshotDto();
            dto.setTitle(task.getTitle());
            dto.setDescription(task.getDescription());
            dto.setStatus(task.getStatus());
            dto.setPriority(task.getPriority());
            dto.setDueDate(task.getDueDate());
            dto.setAssigneeEmail(task.getAssigneeEmail());
            dto.setEstimatedHours(task.getEstimatedHours());
            if (task.getComments() != null) {
                dto.setComments(task.getComments().stream().map(TaskCommentSnapshotDto::fromEntity).collect(Collectors.toList()));
            }
            if (task.getSubtasks() != null) {
                dto.setSubtasks(task.getSubtasks().stream().map(TaskSnapshotDto::fromEntity).collect(Collectors.toList()));
            }
            return dto;
        }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public TaskStatus getStatus() { return status; }
        public void setStatus(TaskStatus status) { this.status = status; }
        public TaskPriority getPriority() { return priority; }
        public void setPriority(TaskPriority priority) { this.priority = priority; }
        public LocalDate getDueDate() { return dueDate; }
        public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
        public String getAssigneeEmail() { return assigneeEmail; }
        public void setAssigneeEmail(String assigneeEmail) { this.assigneeEmail = assigneeEmail; }
        public Double getEstimatedHours() { return estimatedHours; }
        public void setEstimatedHours(Double estimatedHours) { this.estimatedHours = estimatedHours; }
        public List<TaskCommentSnapshotDto> getComments() { return comments; }
        public void setComments(List<TaskCommentSnapshotDto> comments) { this.comments = comments; }
        public List<TaskSnapshotDto> getSubtasks() { return subtasks; }
        public void setSubtasks(List<TaskSnapshotDto> subtasks) { this.subtasks = subtasks; }
    }

    public static class TaskCommentSnapshotDto {
        private String authorEmail;
        private String content;

        public TaskCommentSnapshotDto() {}
        public TaskCommentSnapshotDto(String authorEmail, String content) {
            this.authorEmail = authorEmail;
            this.content = content;
        }

        public static TaskCommentSnapshotDto fromEntity(TaskComment comment) {
            return new TaskCommentSnapshotDto(comment.getAuthorEmail(), comment.getContent());
        }

        public String getAuthorEmail() { return authorEmail; }
        public void setAuthorEmail(String authorEmail) { this.authorEmail = authorEmail; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
}
