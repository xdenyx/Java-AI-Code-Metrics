package com.research.tasktracker.controller;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.OverdueCheckResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.SimulatedEmail;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.service.NotificationService;
import com.research.tasktracker.service.SimulatedEmailService;
import com.research.tasktracker.service.TaskService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final SimulatedEmailService simulatedEmailService;
    private final TaskService taskService;

    public NotificationController(
            NotificationService notificationService,
            SimulatedEmailService simulatedEmailService,
            TaskService taskService) {
        this.notificationService = notificationService;
        this.simulatedEmailService = simulatedEmailService;
        this.taskService = taskService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PagedResponse<NotificationResponse>> searchNotifications(
            @RequestParam(required = false) String recipientEmail,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(required = false) Long taskId,
            @RequestParam(required = false) Boolean unreadOnly,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(
                notificationService.searchNotifications(recipientEmail, type, taskId, unreadOnly, pageable)
        );
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<PagedResponse<NotificationResponse>> getMyNotifications(
            Authentication authentication,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(required = false) Boolean unreadOnly,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(
                notificationService.getMyNotifications(authentication.getName(), type, unreadOnly, pageable)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<NotificationResponse> getNotificationById(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                notificationService.getNotificationById(id, authentication.getName(), isAdmin(authentication))
        );
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                notificationService.markAsRead(id, authentication.getName(), isAdmin(authentication))
        );
    }

    @PostMapping("/overdue-check")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OverdueCheckResponse> triggerOverdueCheck(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        int count = taskService.checkAndNotifyOverdueTasks(effectiveDate);
        return ResponseEntity.ok(new OverdueCheckResponse(effectiveDate, count));
    }

    @GetMapping("/emails")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SimulatedEmail>> getSimulatedEmails(
            @RequestParam(required = false) String recipientEmail) {
        if (recipientEmail != null && !recipientEmail.trim().isEmpty()) {
            return ResponseEntity.ok(simulatedEmailService.getSentEmailsForRecipient(recipientEmail));
        }
        return ResponseEntity.ok(simulatedEmailService.getSentEmails());
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
