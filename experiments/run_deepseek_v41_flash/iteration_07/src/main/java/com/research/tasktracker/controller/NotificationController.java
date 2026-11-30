package com.research.tasktracker.controller;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.OverdueScanResponse;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.service.NotificationService;
import com.research.tasktracker.service.TaskService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final TaskService taskService;

    public NotificationController(NotificationService notificationService, TaskService taskService) {
        this.notificationService = notificationService;
        this.taskService = taskService;
    }

    @GetMapping
    public List<NotificationResponse> getNotifications(
            @RequestParam(required = false) String recipient,
            @RequestParam(required = false) NotificationType type) {
        return notificationService.find(recipient, type);
    }

    @GetMapping("/{id}")
    public NotificationResponse getNotificationById(@PathVariable Long id) {
        return notificationService.findById(id);
    }

    @PostMapping("/scan-overdue")
    public OverdueScanResponse scanOverdue() {
        int published = taskService.publishOverdueTaskEvents();
        return new OverdueScanResponse(published);
    }
}
