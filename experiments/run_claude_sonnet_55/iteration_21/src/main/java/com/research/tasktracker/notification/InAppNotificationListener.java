package com.research.tasktracker.notification;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskMentionedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class InAppNotificationListener {

    private final NotificationRepository notificationRepository;

    public InAppNotificationListener(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @EventListener
    public void onAssigned(TaskAssignedEvent event) {
        store(event.getAssigneeEmail(), NotificationType.ASSIGNED, event.getTaskId(),
                "Task '" + event.getTaskTitle() + "' has been assigned to you");
    }

    @EventListener
    public void onOverdue(TaskOverdueEvent event) {
        store(event.getAssigneeEmail(), NotificationType.OVERDUE, event.getTaskId(),
                "Task '" + event.getTaskTitle() + "' is overdue (due " + event.getDueDate() + ")");
    }

    @EventListener
    public void onMentioned(TaskMentionedEvent event) {
        store(event.getMentionedUsername(), NotificationType.MENTION, event.getTaskId(),
                event.getAuthor() + " mentioned you in a comment on task '"
                        + event.getTaskTitle() + "'");
    }

    private void store(String recipient, NotificationType type, Long taskId, String message) {
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setType(type);
        n.setTaskId(taskId);
        n.setMessage(message);
        n.setCreatedAt(LocalDateTime.now());
        n.setRead(false);
        notificationRepository.save(n);
    }
}
