package com.research.tasktracker.event;

import com.research.tasktracker.service.SimulatedEmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmailNotificationListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailNotificationListener.class);

    private final SimulatedEmailService simulatedEmailService;

    public EmailNotificationListener(SimulatedEmailService simulatedEmailService) {
        this.simulatedEmailService = simulatedEmailService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleTaskAssigned(TaskAssignedEvent event) {
        if (event == null || !hasText(event.getAssigneeEmail())) {
            return;
        }
        String subject = "Task Assigned: " + event.getTaskTitle();
        StringBuilder body = new StringBuilder();
        body.append("You have been assigned to task '").append(event.getTaskTitle()).append("' (ID: ")
                .append(event.getTaskId()).append(", Project ID: ").append(event.getProjectId()).append(").");
        if (event.getPriority() != null) {
            body.append(" Priority: ").append(event.getPriority().name()).append(".");
        }
        if (event.getDueDate() != null) {
            body.append(" Due date: ").append(event.getDueDate()).append(".");
        }
        simulatedEmailService.sendEmail(
                event.getAssigneeEmail(),
                subject,
                body.toString(),
                "TASK_ASSIGNED",
                event.getTaskId()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleTaskOverdue(TaskOverdueEvent event) {
        if (event == null) {
            return;
        }
        if (!hasText(event.getAssigneeEmail())) {
            LOGGER.debug("Skipping overdue email dispatch for unassigned taskId={}", event.getTaskId());
            return;
        }
        String subject = "Task Overdue: " + event.getTaskTitle();
        StringBuilder body = new StringBuilder();
        body.append("Task '").append(event.getTaskTitle()).append("' (ID: ").append(event.getTaskId())
                .append(", Project ID: ").append(event.getProjectId()).append(") is overdue.");
        if (event.getDueDate() != null) {
            body.append(" Due date was ").append(event.getDueDate()).append(".");
        }
        if (event.getPriority() != null) {
            body.append(" Priority: ").append(event.getPriority().name()).append(".");
        }
        simulatedEmailService.sendEmail(
                event.getAssigneeEmail(),
                subject,
                body.toString(),
                "TASK_OVERDUE",
                event.getTaskId()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleTaskCommentMentioned(TaskCommentMentionedEvent event) {
        if (event == null || !hasText(event.getMentionedUserEmail())) {
            return;
        }
        String subject = "Mentioned in Task: " + event.getTaskTitle();
        StringBuilder body = new StringBuilder();
        body.append(event.getAuthorEmail()).append(" mentioned you in a comment on task '")
                .append(event.getTaskTitle()).append("' (ID: ").append(event.getTaskId())
                .append(", Project ID: ").append(event.getProjectId()).append("): ")
                .append(event.getCommentContent());
        simulatedEmailService.sendEmail(
                event.getMentionedUserEmail(),
                subject,
                body.toString(),
                "TASK_MENTIONED",
                event.getTaskId()
        );
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
