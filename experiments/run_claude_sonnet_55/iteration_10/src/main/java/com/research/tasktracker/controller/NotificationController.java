package com.research.tasktracker.controller;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.notification.SimulatedEmail;
import com.research.tasktracker.notification.SimulatedEmailService;
import com.research.tasktracker.service.NotificationService;
import com.research.tasktracker.service.TaskService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class NotificationController {

    private final NotificationService notificationService;
    private final TaskService taskService;
    private final SimulatedEmailService emailService;

    public NotificationController(NotificationService notificationService, TaskService taskService,
                                  SimulatedEmailService emailService) {
        this.notificationService = notificationService;
        this.taskService = taskService;
        this.emailService = emailService;
    }

    @GetMapping("/notifications")
    public List<NotificationResponse> list(@RequestParam String email,
                                           @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return notificationService.list(email, unreadOnly);
    }

    @GetMapping("/notifications/mentions")
    public List<NotificationResponse> listForUser(@RequestParam String username,
                                                  @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return notificationService.listForUser(username, unreadOnly);
    }

    @PutMapping("/notifications/{id}/read")
    public NotificationResponse markRead(@PathVariable Long id) {
        return notificationService.markRead(id);
    }

    @PostMapping("/projects/{projectId}/tasks/overdue/notify")
    public Map<String, Integer> notifyOverdue(@PathVariable Long projectId) {
        Map<String, Integer> body = new HashMap<>();
        body.put("notified", taskService.notifyOverdue(projectId));
        return body;
    }

    @GetMapping("/admin/notifications/emails")
    public List<SimulatedEmail> sentEmails() {
        return emailService.getSent();
    }
}
