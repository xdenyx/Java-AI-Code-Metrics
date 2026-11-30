package com.research.tasktracker.event;

import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.service.NotificationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class InAppNotificationListener {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_MESSAGE_LENGTH = 1000;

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
                truncate(title, MAX_TITLE_LENGTH),
                truncate(message.toString(), MAX_MESSAGE_LENGTH)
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
                truncate(title, MAX_TITLE_LENGTH),
                truncate(message.toString(), MAX_MESSAGE_LENGTH)
        );
    }

    @EventListener
    public void handleTaskCommentMentioned(TaskCommentMentionedEvent event) {
        if (event == null || event.getMentionedUserEmail() == null) {
            return;
        }
        String title = "Mentioned in Task: " + event.getTaskTitle();
        String message = event.getAuthorEmail() + " mentioned you in a comment on task '" 
                + event.getTaskTitle() + "': " + event.getCommentContent();
        notificationService.createNotification(
                event.getTaskId(),
                event.getProjectId(),
                event.getMentionedUserEmail(),
                NotificationType.TASK_MENTIONED,
                truncate(title, MAX_TITLE_LENGTH),
                truncate(message, MAX_MESSAGE_LENGTH)
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }
}
