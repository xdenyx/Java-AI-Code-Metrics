package com.research.tasktracker.event;

import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.service.NotificationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class InAppNotificationListener {

    private final NotificationService notificationService;

    public InAppNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    public void handleTaskAssigned(TaskAssignedEvent event) {
        if (event == null) {
            return;
        }
        String title = "Task Assigned: " + event.getTaskTitle();
        StringBuilder message = new StringBuilder();
        message.append("Task '").append(event.getTaskTitle()).append("' has been assigned to ")
                .append(event.getAssigneeEmail()).append(".");
        if (event.getDueDate() != null) {
            message.append(" Due date: ").append(event.getDueDate()).append(".");
        }
        notificationService.createNotification(
                event.getTaskId(),
                event.getProjectId(),
                event.getAssigneeEmail(),
                NotificationType.TASK_ASSIGNED,
                title,
                message.toString()
        );
    }

    @EventListener
    public void handleTaskOverdue(TaskOverdueEvent event) {
        if (event == null) {
            return;
        }
        String title = "Task Overdue: " + event.getTaskTitle();
        StringBuilder message = new StringBuilder();
        message.append("Task '").append(event.getTaskTitle()).append("' is overdue");
        if (event.getDueDate() != null) {
            message.append(" (due date: ").append(event.getDueDate()).append(")");
        }
        message.append(".");
        notificationService.createNotification(
                event.getTaskId(),
                event.getProjectId(),
                event.getAssigneeEmail(),
                NotificationType.TASK_OVERDUE,
                title,
                message.toString()
        );
    }
}
