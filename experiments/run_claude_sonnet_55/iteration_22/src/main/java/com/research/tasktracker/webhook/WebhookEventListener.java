package com.research.tasktracker.webhook;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.WebhookEventType;
import com.research.tasktracker.service.WebhookService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WebhookEventListener {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookEventListener.class);

    private final WebhookService webhookService;

    public WebhookEventListener(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @EventListener
    public void onAssigned(TaskAssignedEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("assignee", event.getAssigneeEmail());
        publish(event.getProjectId(), WebhookEventType.TASK_ASSIGNED, data);
    }

    @EventListener
    public void onOverdue(TaskOverdueEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", event.getTaskId());
        data.put("title", event.getTaskTitle());
        data.put("assignee", event.getAssigneeEmail());
        data.put("dueDate", String.valueOf(event.getDueDate()));
        publish(event.getProjectId(), WebhookEventType.TASK_OVERDUE, data);
    }

    private void publish(Long projectId, WebhookEventType type, Map<String, Object> data) {
        if (projectId == null) {
            return;
        }
        try {
            webhookService.publish(projectId, type, data);
        } catch (RuntimeException e) {
            LOG.warn("Could not queue webhook {}: {}", type, e.getMessage());
        }
    }
}
