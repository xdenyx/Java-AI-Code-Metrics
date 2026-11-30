package com.research.tasktracker.listener;

import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.event.TaskAssignedEvent;
import com.research.tasktracker.model.event.TaskOverdueEvent;
import com.research.tasktracker.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    public void onTaskAssigned(TaskAssignedEvent event) {
        String recipient = event.getAssigneeEmail();
        String message = "Task '" + event.getTaskTitle() + "' assigned to " + recipient;
        log.info("Simulating email dispatch to {} for task {}: {}", recipient, event.getTaskId(), message);
        notificationService.store(NotificationType.TASK_ASSIGNED, recipient, message, event.getTaskId());
    }

    @EventListener
    public void onTaskOverdue(TaskOverdueEvent event) {
        String recipient = event.getAssigneeEmail();
        if (recipient == null || recipient.trim().isEmpty()) {
            recipient = NotificationService.DEFAULT_RECIPIENT;
        }
        String message = "Task '" + event.getTaskTitle() + "' is overdue (due " + event.getDueDate() + ")";
        log.info("Simulating email dispatch to {} for overdue task {}: {}", recipient, event.getTaskId(), message);
        notificationService.store(NotificationType.TASK_OVERDUE, recipient, message, event.getTaskId());
    }
}
