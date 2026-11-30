package com.research.tasktracker.listener;

import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.repository.NotificationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class CommentNotificationListener {

    private final NotificationRepository notificationRepository;

    public CommentNotificationListener(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @EventListener
    public void handleTaskCommentMentionEvent(TaskCommentMentionEvent event) {
        String email = event.getMentionedEmail();
        if (email != null && !email.trim().isEmpty()) {
            String message = "You were mentioned in a comment by " + event.getComment().getAuthorEmail() +
                    " on task: " + event.getComment().getTask().getTitle();
            Notification notification = new Notification(email, message);
            notificationRepository.save(notification);
        }
    }
}
