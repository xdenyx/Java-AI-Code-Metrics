package com.research.tasktracker.controller;

import com.research.tasktracker.dto.WebhookDeliveryLogDto;
import com.research.tasktracker.dto.WebhookSubscriptionDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.WebhookService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class WebhookController {

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryLogRepository deliveryLogRepository;
    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final WebhookService webhookService;
    private final AuditService auditService;

    public WebhookController(WebhookSubscriptionRepository subscriptionRepository,
                             WebhookDeliveryLogRepository deliveryLogRepository,
                             ProjectRepository projectRepository,
                             ProjectService projectService,
                             WebhookService webhookService,
                             AuditService auditService) {
        this.subscriptionRepository = subscriptionRepository;
        this.deliveryLogRepository = deliveryLogRepository;
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.webhookService = webhookService;
        this.auditService = auditService;
    }

    @GetMapping("/projects/{projectId}/webhooks")
    public ResponseEntity<List<WebhookSubscriptionDto>> getSubscriptions(@PathVariable Long projectId) {
        try {
            if (!projectRepository.existsById(projectId)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }
            validateProjectOwner(projectId);
            List<WebhookSubscriptionDto> subs = subscriptionRepository.findByProjectId(projectId).stream()
                    .map(WebhookSubscriptionDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(subs);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/webhooks")
    public ResponseEntity<?> createSubscription(@PathVariable Long projectId, @Valid @RequestBody WebhookSubscriptionDto dto) {
        try {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

            validateProjectOwner(projectId);

            WebhookSubscription sub = new WebhookSubscription(project, dto.getUrl(), dto.getSecret(), dto.isActive());
            WebhookSubscription saved = subscriptionRepository.save(sub);
            auditService.log("CREATE", "WebhookSubscription", saved.getId(), "Created webhook subscription for URL: " + saved.getUrl());

            return ResponseEntity.status(HttpStatus.CREATED).body(WebhookSubscriptionDto.fromEntity(saved));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @DeleteMapping("/webhooks/{subscriptionId}")
    public ResponseEntity<?> deleteSubscription(@PathVariable Long subscriptionId) {
        try {
            WebhookSubscription sub = subscriptionRepository.findById(subscriptionId)
                    .orElseThrow(() -> new RuntimeException("Webhook subscription not found with id: " + subscriptionId));

            if (sub.getProject() != null) {
                validateProjectOwner(sub.getProject().getId());
            }

            subscriptionRepository.delete(sub);
            auditService.log("DELETE", "WebhookSubscription", subscriptionId, "Deleted webhook subscription id: " + subscriptionId);

            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @GetMapping("/webhooks/{subscriptionId}/logs")
    public ResponseEntity<List<WebhookDeliveryLogDto>> getDeliveryLogs(@PathVariable Long subscriptionId) {
        try {
            WebhookSubscription sub = subscriptionRepository.findById(subscriptionId)
                    .orElseThrow(() -> new RuntimeException("Webhook subscription not found with id: " + subscriptionId));

            if (sub.getProject() != null) {
                validateProjectOwner(sub.getProject().getId());
            }

            List<WebhookDeliveryLogDto> logs = deliveryLogRepository.findBySubscriptionId(subscriptionId).stream()
                    .map(WebhookDeliveryLogDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(logs);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/webhooks/process-retries")
    public ResponseEntity<?> processRetries() {
        try {
            int count = webhookService.processRetryQueue();
            return ResponseEntity.ok(Map.of("retriedDeliveriesCount", count));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    private void validateProjectOwner(Long projectId) {
        if (isCurrentUserAdmin()) {
            return;
        }
        String email = getCurrentUserEmail();
        if (!projectService.isUserOwner(projectId, email)) {
            throw new SecurityException("Only Project Owners can manage webhook subscriptions");
        }
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }
}
