package com.research.tasktracker.listener;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.event.TaskSlaBreachedEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.service.EmailDispatchSimulationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationRepository notificationRepository;
    private final EmailDispatchSimulationService emailDispatchSimulationService;

    public NotificationEventListener(NotificationRepository notificationRepository,
                                     EmailDispatchSimulationService emailDispatchSimulationService) {
        this.notificationRepository = notificationRepository;
        this.emailDispatchSimulationService = emailDispatchSimulationService;
    }

    @EventListener
    public void onTaskAssigned(TaskAssignedEvent event) {
        if (event.getAssigneeEmail() == null || event.getAssigneeEmail().trim().isEmpty()) {
            return;
        }

        String recipient = event.getAssigneeEmail().trim();
        String title = "Task Assigned: " + event.getTaskTitle();
        String message = "You have been assigned to task '" + event.getTaskTitle() + "' (ID: " + event.getTaskId() + ") by " + event.getAssignedBy() + ".";

        Notification notification = new Notification(
                recipient,
                title,
                message,
                "TASK_ASSIGNED",
                event.getTaskId(),
                event.getTimestamp()
        );
        notificationRepository.save(notification);

        emailDispatchSimulationService.sendEmail(recipient, title, message);
    }

    @EventListener
    public void onTaskOverdue(TaskOverdueEvent event) {
        String recipient = (event.getAssigneeEmail() != null && !event.getAssigneeEmail().trim().isEmpty())
                ? event.getAssigneeEmail().trim()
                : "admin@example.com";

        String title = "Task Overdue: " + event.getTaskTitle();
        String message = "Task '" + event.getTaskTitle() + "' (ID: " + event.getTaskId() + ") was due on " + event.getDueDate() + " and is now overdue.";

        Notification notification = new Notification(
                recipient,
                title,
                message,
                "TASK_OVERDUE",
                event.getTaskId(),
                event.getTimestamp()
        );
        notificationRepository.save(notification);

        emailDispatchSimulationService.sendEmail(recipient, title, message);
    }

    @EventListener
    public void onTaskCommentMention(TaskCommentMentionEvent event) {
        if (event.getRecipientEmail() == null || event.getRecipientEmail().trim().isEmpty()) {
            return;
        }

        String recipient = event.getRecipientEmail().trim();
        String title = "Mentioned in Task Comment: " + event.getTaskTitle();
        String message = "You were mentioned by " + event.getAuthorUsername() + " on task '" + event.getTaskTitle() + "' (ID: " + event.getTaskId() + "): \"" + event.getCommentContent() + "\"";

        Notification notification = new Notification(
                recipient,
                title,
                message,
                "COMMENT_MENTION",
                event.getTaskId(),
                event.getTimestamp()
        );
        notificationRepository.save(notification);

        emailDispatchSimulationService.sendEmail(recipient, title, message);
    }

    @EventListener
    public void onTaskSlaBreached(TaskSlaBreachedEvent event) {
        if (event.getOwnerEmail() == null || event.getOwnerEmail().trim().isEmpty()) {
            return;
        }

        String recipient = event.getOwnerEmail().trim();
        String title = "SLA Breach & Escalation: " + event.getTaskTitle();
        String message = "Task '" + event.getTaskTitle() + "' (ID: " + event.getTaskId()
                + ") breached SLA. Priority escalated from " + event.getPreviousPriority()
                + " to " + event.getNewPriority() + " and reassigned to you as project owner.";

        Notification notification = new Notification(
                recipient,
                title,
                message,
                "SLA_ESCALATION",
                event.getTaskId(),
                event.getTimestamp()
        );
        notificationRepository.save(notification);

        emailDispatchSimulationService.sendEmail(recipient, title, message);
    }
}
