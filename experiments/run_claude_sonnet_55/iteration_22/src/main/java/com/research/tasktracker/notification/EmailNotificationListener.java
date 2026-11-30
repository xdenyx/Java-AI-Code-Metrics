package com.research.tasktracker.notification;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationListener {

    private final SimulatedEmailService emailService;

    public EmailNotificationListener(SimulatedEmailService emailService) {
        this.emailService = emailService;
    }

    @EventListener
    public void onAssigned(TaskAssignedEvent event) {
        emailService.send(event.getAssigneeEmail(),
                "Task assigned: " + event.getTaskTitle(),
                "You have been assigned task #" + event.getTaskId() + " '" + event.getTaskTitle() + "'.");
    }

    @EventListener
    public void onOverdue(TaskOverdueEvent event) {
        emailService.send(event.getAssigneeEmail(),
                "Task overdue: " + event.getTaskTitle(),
                "Task #" + event.getTaskId() + " '" + event.getTaskTitle()
                        + "' was due on " + event.getDueDate() + ".");
    }
}
