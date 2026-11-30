package com.research.tasktracker.event;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WebhookEventType;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class WebhookEventPublisher {

    private final ApplicationEventPublisher eventPublisher;

    public WebhookEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void publishTaskEvent(WebhookEventType eventType, Task task) {
        if (eventPublisher == null || eventType == null || task == null || task.getProject() == null) {
            return;
        }
        Long projectId = task.getProject().getId();
        if (projectId == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", task.getId());
        data.put("projectId", projectId);
        data.put("title", task.getTitle());
        data.put("status", task.getStatus() != null ? task.getStatus().name() : null);
        data.put("priority", task.getPriority() != null ? task.getPriority().name() : null);
        data.put("assigneeEmail", task.getAssigneeEmail());
        data.put("dueDate", task.getDueDate() != null ? task.getDueDate().toString() : null);

        eventPublisher.publishEvent((Object) new WebhookDomainEvent(
                this,
                projectId,
                eventType,
                "Task",
                task.getId(),
                data,
                LocalDateTime.now()
        ));
    }

    public void publishProjectEvent(WebhookEventType eventType, Project project) {
        if (eventPublisher == null || eventType == null || project == null || project.getId() == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("projectId", project.getId());
        data.put("name", project.getName());
        data.put("ownerEmail", project.getOwnerEmail());
        data.put("archived", project.isArchived());

        eventPublisher.publishEvent((Object) new WebhookDomainEvent(
                this,
                project.getId(),
                eventType,
                "Project",
                project.getId(),
                data,
                LocalDateTime.now()
        ));
    }
}