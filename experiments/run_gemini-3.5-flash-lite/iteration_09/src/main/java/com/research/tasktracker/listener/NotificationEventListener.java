package com.research.tasktracker.listener;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationRepository notificationRepository;

    public NotificationEventListener(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @EventListener
    public void handleTaskAssignedEvent(TaskAssignedEvent event) {
        String email = event.getAssigneeEmail();
        if (email != null && !email.trim().isEmpty()) {
            String message = "You have been assigned to task: " + event.getTask().getTitle();
            Notification notification = new Notification(email, message);
            notificationRepository.save(notification);
        }
    }

    @EventListener
    public void handleTaskOverdueEvent(TaskOverdueEvent event) {
        String email = event.getTask().getAssigneeEmail();
        if (email != null && !email.trim().isEmpty()) {
            String message = "Task is overdue: " + event.getTask().getTitle();
            Notification notification = new Notification(email, message);
            notificationRepository.save(notification);
        }
    }
}
