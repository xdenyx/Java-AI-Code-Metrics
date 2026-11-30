package com.research.tasktracker.mapper;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class DtoMapper {

    private DtoMapper() {
    }

    public static TaskResponse toTaskResponse(Task task) {
        TaskResponse response = new TaskResponse();
        response.setId(task.getId());
        response.setTitle(task.getTitle());
        response.setDescription(task.getDescription());
        response.setStatus(task.getStatus());
        response.setPriority(task.getPriority());
        response.setDueDate(task.getDueDate());
        response.setAssigneeEmail(task.getAssigneeEmail());
        response.setEstimatedHours(task.getEstimatedHours());
        response.setResolutionComment(task.getResolutionComment());
        response.setOverdue(isOverdue(task));
        if (task.getProject() != null) {
            response.setProjectId(task.getProject().getId());
        }
        if (task.getParentTask() != null) {
            response.setParentTaskId(task.getParentTask().getId());
        }
        if (task.getSprint() != null) {
            response.setSprintId(task.getSprint().getId());
        }

        List<Long> subtaskIds = new ArrayList<>();
        if (task.getSubtasks() != null) {
            for (Task subtask : task.getSubtasks()) {
                if (subtask != null && subtask.getId() != null) {
                    subtaskIds.add(subtask.getId());
                }
            }
        }
        response.setSubtaskIds(subtaskIds);

        List<Long> blockerIds = new ArrayList<>();
        if (task.getBlockers() != null) {
            for (Task blocker : task.getBlockers()) {
                if (blocker != null && blocker.getId() != null) {
                    blockerIds.add(blocker.getId());
                }
            }
        }
        response.setBlockerIds(blockerIds);
        response.setLabels(toLabelResponses(task.getLabels()));

        return response;
    }

    public static boolean isOverdue(Task task) {
        if (task == null || task.getDueDate() == null) {
            return false;
        }
        if (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED) {
            return false;
        }
        return task.getDueDate().isBefore(LocalDate.now());
    }

    public static List<TaskResponse> toTaskResponses(List<Task> tasks) {
        List<TaskResponse> responses = new ArrayList<>();
        if (tasks == null) {
            return responses;
        }
        for (Task task : tasks) {
            responses.add(toTaskResponse(task));
        }
        return responses;
    }

    public static ProjectResponse toProjectResponse(Project project) {
        ProjectResponse response = new ProjectResponse();
        response.setId(project.getId());
        response.setName(project.getName());
        response.setDescription(project.getDescription());
        response.setCreatedAt(project.getCreatedAt());
        response.setTasks(toTaskResponses(project.getTasks()));
        return response;
    }

    public static List<ProjectResponse> toProjectResponses(List<Project> projects) {
        List<ProjectResponse> responses = new ArrayList<>();
        if (projects == null) {
            return responses;
        }
        for (Project project : projects) {
            responses.add(toProjectResponse(project));
        }
        return responses;
    }

    public static AuditLogResponse toAuditLogResponse(AuditLog auditLog) {
        AuditLogResponse response = new AuditLogResponse();
        response.setId(auditLog.getId());
        response.setEntityType(auditLog.getEntityType());
        response.setEntityId(auditLog.getEntityId());
        response.setAction(auditLog.getAction());
        response.setPrincipal(auditLog.getPrincipal());
        response.setDetails(auditLog.getDetails());
        response.setTimestamp(auditLog.getTimestamp());
        return response;
    }

    public static List<AuditLogResponse> toAuditLogResponses(List<AuditLog> auditLogs) {
        List<AuditLogResponse> responses = new ArrayList<>();
        if (auditLogs == null) {
            return responses;
        }
        for (AuditLog auditLog : auditLogs) {
            responses.add(toAuditLogResponse(auditLog));
        }
        return responses;
    }

    public static NotificationResponse toNotificationResponse(Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setType(notification.getType());
        response.setRecipient(notification.getRecipient());
        response.setMessage(notification.getMessage());
        response.setTaskId(notification.getTaskId());
        response.setCreatedAt(notification.getCreatedAt());
        response.setRead(notification.isRead());
        return response;
    }

    public static List<NotificationResponse> toNotificationResponses(List<Notification> notifications) {
        List<NotificationResponse> responses = new ArrayList<>();
        if (notifications == null) {
            return responses;
        }
        for (Notification notification : notifications) {
            responses.add(toNotificationResponse(notification));
        }
        return responses;
    }

    public static LabelResponse toLabelResponse(Label label) {
        LabelResponse response = new LabelResponse();
        response.setId(label.getId());
        if (label.getProject() != null) {
            response.setProjectId(label.getProject().getId());
        }
        response.setName(label.getName());
        response.setColor(label.getColor());
        response.setCreatedAt(label.getCreatedAt());
        return response;
    }

    public static List<LabelResponse> toLabelResponses(Collection<Label> labels) {
        List<LabelResponse> responses = new ArrayList<>();
        if (labels == null) {
            return responses;
        }
        for (Label label : labels) {
            if (label != null) {
                responses.add(toLabelResponse(label));
            }
        }
        return responses;
    }
}
