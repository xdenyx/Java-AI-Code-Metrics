package com.research.tasktracker.dto;

import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProjectSnapshot {

    private Integer version;
    private String name;
    private String description;
    private LocalDateTime exportedAt;
    private String exportedBy;
    private List<SprintSnap> sprints = new ArrayList<>();
    private List<LabelSnap> labels = new ArrayList<>();
    private List<TaskSnap> tasks = new ArrayList<>();

    public ProjectSnapshot() {
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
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

    public LocalDateTime getExportedAt() {
        return exportedAt;
    }

    public void setExportedAt(LocalDateTime exportedAt) {
        this.exportedAt = exportedAt;
    }

    public String getExportedBy() {
        return exportedBy;
    }

    public void setExportedBy(String exportedBy) {
        this.exportedBy = exportedBy;
    }

    public List<SprintSnap> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintSnap> sprints) {
        this.sprints = sprints;
    }

    public List<LabelSnap> getLabels() {
        return labels;
    }

    public void setLabels(List<LabelSnap> labels) {
        this.labels = labels;
    }

    public List<TaskSnap> getTasks() {
        return tasks;
    }

    public void setTasks(List<TaskSnap> tasks) {
        this.tasks = tasks;
    }

    public static class SprintSnap {
        private String ref;
        private String name;
        private SprintStatus status;
        private LocalDate startDate;
        private LocalDate endDate;

        public SprintSnap() {
        }

        public String getRef() {
            return ref;
        }

        public void setRef(String ref) {
            this.ref = ref;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public SprintStatus getStatus() {
            return status;
        }

        public void setStatus(SprintStatus status) {
            this.status = status;
        }

        public LocalDate getStartDate() {
            return startDate;
        }

        public void setStartDate(LocalDate startDate) {
            this.startDate = startDate;
        }

        public LocalDate getEndDate() {
            return endDate;
        }

        public void setEndDate(LocalDate endDate) {
            this.endDate = endDate;
        }
    }

    public static class LabelSnap {
        private String name;
        private String color;

        public LabelSnap() {
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getColor() {
            return color;
        }

        public void setColor(String color) {
            this.color = color;
        }
    }

    public static class CommentSnap {
        private String author;
        private String text;
        private LocalDateTime createdAt;

        public CommentSnap() {
        }

        public String getAuthor() {
            return author;
        }

        public void setAuthor(String author) {
            this.author = author;
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }
    }

    public static class TaskSnap {
        private String ref;
        private String title;
        private String description;
        private TaskStatus status;
        private TaskPriority priority;
        private LocalDate dueDate;
        private String assigneeEmail;
        private Double estimatedHours;
        private String parentRef;
        private String sprintRef;
        private List<String> labels = new ArrayList<>();
        private List<String> blockedByRefs = new ArrayList<>();
        private List<CommentSnap> comments = new ArrayList<>();

        public TaskSnap() {
        }

        public String getRef() {
            return ref;
        }

        public void setRef(String ref) {
            this.ref = ref;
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

        public Double getEstimatedHours() {
            return estimatedHours;
        }

        public void setEstimatedHours(Double estimatedHours) {
            this.estimatedHours = estimatedHours;
        }

        public String getParentRef() {
            return parentRef;
        }

        public void setParentRef(String parentRef) {
            this.parentRef = parentRef;
        }

        public String getSprintRef() {
            return sprintRef;
        }

        public void setSprintRef(String sprintRef) {
            this.sprintRef = sprintRef;
        }

        public List<String> getLabels() {
            return labels;
        }

        public void setLabels(List<String> labels) {
            this.labels = labels;
        }

        public List<String> getBlockedByRefs() {
            return blockedByRefs;
        }

        public void setBlockedByRefs(List<String> blockedByRefs) {
            this.blockedByRefs = blockedByRefs;
        }

        public List<CommentSnap> getComments() {
            return comments;
        }

        public void setComments(List<CommentSnap> comments) {
            this.comments = comments;
        }
    }
}
