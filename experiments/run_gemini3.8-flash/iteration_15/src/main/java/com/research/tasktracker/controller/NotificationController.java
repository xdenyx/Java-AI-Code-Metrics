package com.research.tasktracker.controller;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.EmailDispatchSimulationService;
import com.research.tasktracker.service.NotificationService;
import com.research.tasktracker.service.TaskService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final TaskService taskService;
    private final EmailDispatchSimulationService emailDispatchSimulationService;

    public NotificationController(NotificationService notificationService,
                                  TaskService taskService,
                                  EmailDispatchSimulationService emailDispatchSimulationService) {
        this.notificationService = notificationService;
        this.taskService = taskService;
        this.emailDispatchSimulationService = emailDispatchSimulationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            @RequestParam(value = "recipientEmail", required = false) String recipientEmail,
            @RequestParam(value = "unreadOnly", required = false, defaultValue = "false") boolean unreadOnly) {
        String targetEmail = recipientEmail;
        if (targetEmail == null || targetEmail.trim().isEmpty()) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()) {
                targetEmail = auth.getName();
            }
        }

        List<NotificationResponse> notifications = notificationService.getNotifications(targetEmail, unreadOnly);
        return ResponseEntity.ok(notifications);
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsReadPatch(@PathVariable("id") Long id) {
        NotificationResponse updated = notificationService.markAsRead(id);
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsReadPut(@PathVariable("id") Long id) {
        NotificationResponse updated = notificationService.markAsRead(id);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/trigger-overdue")
    public ResponseEntity<List<TaskResponse>> triggerOverdueCheck() {
        List<TaskResponse> overdueTasks = taskService.checkAndNotifyOverdueTasks();
        return ResponseEntity.ok(overdueTasks);
    }

    @GetMapping("/emails")
    public ResponseEntity<List<EmailDispatchSimulationService.DispatchedEmail>> getDispatchedEmails(
            @RequestParam(value = "recipient", required = false) String recipient) {
        if (recipient != null && !recipient.trim().isEmpty()) {
            return ResponseEntity.ok(emailDispatchSimulationService.getDispatchedEmailsForRecipient(recipient));
        }
        return ResponseEntity.ok(emailDispatchSimulationService.getAllDispatchedEmails());
    }
}
