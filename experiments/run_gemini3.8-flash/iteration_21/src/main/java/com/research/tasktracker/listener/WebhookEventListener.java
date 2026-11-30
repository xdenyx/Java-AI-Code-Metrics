package com.research.tasktracker.listener;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskCommentAddedEvent;
import com.research.tasktracker.event.TaskCreatedEvent;
import com.research.tasktracker.event.TaskDeletedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.event.TaskSlaBreachedEvent;
import com.research.tasktracker.event.TaskStatusChangedEvent;
import com.research.tasktracker.event.TaskUpdatedEvent;
import com.research.tasktracker.service.WebhookService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WebhookEventListener {

    private final WebhookService webhookService;

    public WebhookEventListener(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @EventListener
    public void onTaskCreated(TaskCreatedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("status", event.getStatus());
        data.put("priority", event.getPriority());
        data.put("assigneeEmail", event.getAssigneeEmail());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_CREATED", data);
    }

    @EventListener
    public void onTaskUpdated(TaskUpdatedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("status", event.getStatus());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_UPDATED", data);
    }

    @EventListener
    public void onTaskStatusChanged(TaskStatusChangedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("oldStatus", event.getOldStatus());
        data.put("newStatus", event.getNewStatus());
        data.put("comment", event.getComment());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_STATUS_CHANGED", data);
    }

    @EventListener
    public void onTaskDeleted(TaskDeletedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_DELETED", data);
    }

    @EventListener
    public void onTaskAssigned(TaskAssignedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("assigneeEmail", event.getAssigneeEmail());
        data.put("assignedBy", event.getAssignedBy());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_ASSIGNED", data);
    }

    @EventListener
    public void onTaskOverdue(TaskOverdueEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("dueDate", event.getDueDate() != null ? event.getDueDate().toString() : null);
        data.put("assigneeEmail", event.getAssigneeEmail());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_OVERDUE", data);
    }

    @EventListener
    public void onTaskSlaBreached(TaskSlaBreachedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("previousPriority", event.getPreviousPriority().name());
        data.put("newPriority", event.getNewPriority().name());
        data.put("ownerEmail", event.getOwnerEmail());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "SLA_BREACHED", data);
    }

    @EventListener
    public void onTaskCommentAdded(TaskCommentAddedEvent event) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("commentId", event.getCommentId());
        data.put("taskId", event.getTaskId());
        data.put("authorUsername", event.getAuthorUsername());
        data.put("content", event.getContent());
        data.put("timestamp", event.getTimestamp().toString());
        webhookService.dispatchEvent(event.getProjectId(), "TASK_COMMENT_ADDED", data);
    }
}
