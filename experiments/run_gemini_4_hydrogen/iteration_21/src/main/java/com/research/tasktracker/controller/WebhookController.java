package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.UpdateWebhookActiveRequest;
import com.research.tasktracker.dto.WebhookDeliveryLogResponse;
import com.research.tasktracker.dto.WebhookRetryBatchResponse;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.dto.WebhookSubscriptionResponse;
import com.research.tasktracker.model.WebhookDeliveryStatus;
import com.research.tasktracker.service.WebhookService;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/projects/{projectId}/webhooks")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookSubscriptionResponse> createWebhook(
            @PathVariable Long projectId,
            @Valid @RequestBody WebhookSubscriptionRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        WebhookSubscriptionResponse created = webhookService.createSubscription(
                projectId, request, requesterEmail, isAdmin(authentication));
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/webhooks")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<List<WebhookSubscriptionResponse>> getWebhooksByProject(
            @PathVariable Long projectId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.getSubscriptionsByProjectId(
                projectId, requesterEmail, isAdmin(authentication)));
    }

    @GetMapping("/projects/{projectId}/webhooks/{webhookId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookSubscriptionResponse> getWebhookById(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.getSubscriptionById(
                projectId, webhookId, requesterEmail, isAdmin(authentication)));
    }

    @PutMapping("/projects/{projectId}/webhooks/{webhookId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookSubscriptionResponse> updateWebhook(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            @Valid @RequestBody WebhookSubscriptionRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.updateSubscription(
                projectId, webhookId, request, requesterEmail, isAdmin(authentication)));
    }

    @PatchMapping("/projects/{projectId}/webhooks/{webhookId}/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookSubscriptionResponse> setWebhookActive(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            @Valid @RequestBody UpdateWebhookActiveRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.setSubscriptionActive(
                projectId, webhookId, request.getActive(), requesterEmail, isAdmin(authentication)));
    }

    @PostMapping("/projects/{projectId}/webhooks/{webhookId}/rotate-secret")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookSubscriptionResponse> rotateWebhookSecret(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.rotateSecret(
                projectId, webhookId, requesterEmail, isAdmin(authentication)));
    }

    @DeleteMapping("/projects/{projectId}/webhooks/{webhookId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<Void> deleteWebhook(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        webhookService.deleteSubscription(projectId, webhookId, requesterEmail, isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/projects/{projectId}/webhooks/{webhookId}/deliveries")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<PagedResponse<WebhookDeliveryLogResponse>> getWebhookDeliveries(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            @RequestParam(required = false) WebhookDeliveryStatus status,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.getDeliveryLogs(
                projectId, webhookId, status, pageable, requesterEmail, isAdmin(authentication)));
    }

    @GetMapping("/projects/{projectId}/webhooks/{webhookId}/deliveries/{deliveryId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookDeliveryLogResponse> getWebhookDeliveryById(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            @PathVariable Long deliveryId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.getDeliveryLogById(
                projectId, webhookId, deliveryId, requesterEmail, isAdmin(authentication)));
    }

    @PostMapping("/projects/{projectId}/webhooks/{webhookId}/deliveries/{deliveryId}/retry")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<WebhookDeliveryLogResponse> retryDelivery(
            @PathVariable Long projectId,
            @PathVariable Long webhookId,
            @PathVariable Long deliveryId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(webhookService.manualRetryDelivery(
                projectId, webhookId, deliveryId, requesterEmail, isAdmin(authentication)));
    }

    @PostMapping("/webhooks/retry-due")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WebhookRetryBatchResponse> processDueRetries(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime referenceTime) {
        return ResponseEntity.ok(webhookService.processDueRetries(referenceTime));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}