package com.research.tasktracker.controller;

import com.research.tasktracker.dto.WebhookDeliveryLogResponse;
import com.research.tasktracker.dto.WebhookRetryProcessResponse;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.dto.WebhookSubscriptionResponse;
import com.research.tasktracker.model.DeliveryStatus;
import com.research.tasktracker.service.WebhookService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDateTime;
import java.util.List;

@RestController
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping({"/api/projects/{projectId}/webhooks", "/api/projects/{projectId}/webhook-subscriptions"})
    public ResponseEntity<WebhookSubscriptionResponse> registerWebhook(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody WebhookSubscriptionRequest request) {
        WebhookSubscriptionResponse created = webhookService.registerWebhook(projectId, request);
        return new ResponseEntity<WebhookSubscriptionResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping({"/api/projects/{projectId}/webhooks", "/api/projects/{projectId}/webhook-subscriptions"})
    public ResponseEntity<List<WebhookSubscriptionResponse>> getWebhooksByProjectId(
            @PathVariable("projectId") Long projectId) {
        List<WebhookSubscriptionResponse> list = webhookService.getWebhooksByProjectId(projectId);
        return ResponseEntity.ok(list);
    }

    @GetMapping({"/api/projects/{projectId}/webhooks/{webhookId}", "/api/webhooks/{webhookId}"})
    public ResponseEntity<WebhookSubscriptionResponse> getWebhookById(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("webhookId") Long webhookId) {
        WebhookSubscriptionResponse response = webhookService.getWebhookById(projectId, webhookId);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/projects/{projectId}/webhooks/{webhookId}", "/api/webhooks/{webhookId}"})
    public ResponseEntity<WebhookSubscriptionResponse> updateWebhook(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("webhookId") Long webhookId,
            @Valid @RequestBody WebhookSubscriptionRequest request) {
        WebhookSubscriptionResponse updated = webhookService.updateWebhook(projectId, webhookId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/projects/{projectId}/webhooks/{webhookId}", "/api/webhooks/{webhookId}"})
    public ResponseEntity<Void> deleteWebhook(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("webhookId") Long webhookId) {
        webhookService.deleteWebhook(projectId, webhookId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping({"/api/projects/{projectId}/webhooks/{webhookId}/test",
                  "/api/projects/{projectId}/webhooks/{webhookId}/ping",
                  "/api/webhooks/{webhookId}/test",
                  "/api/webhooks/{webhookId}/ping"})
    public ResponseEntity<WebhookDeliveryLogResponse> testWebhook(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("webhookId") Long webhookId) {
        WebhookDeliveryLogResponse log = webhookService.sendTestPing(projectId, webhookId);
        return ResponseEntity.ok(log);
    }

    @GetMapping({"/api/projects/{projectId}/webhooks/{webhookId}/deliveries", "/api/webhooks/{webhookId}/deliveries"})
    public ResponseEntity<List<WebhookDeliveryLogResponse>> getDeliveries(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("webhookId") Long webhookId,
            @RequestParam(value = "status", required = false) DeliveryStatus status) {
        List<WebhookDeliveryLogResponse> deliveries = webhookService.getDeliveriesByWebhook(projectId, webhookId, status);
        return ResponseEntity.ok(deliveries);
    }

    @GetMapping("/api/webhooks/deliveries/{deliveryId}")
    public ResponseEntity<WebhookDeliveryLogResponse> getDeliveryById(
            @PathVariable("deliveryId") Long deliveryId) {
        WebhookDeliveryLogResponse delivery = webhookService.getDeliveryById(deliveryId);
        return ResponseEntity.ok(delivery);
    }

    @PostMapping({"/api/webhooks/deliveries/{deliveryId}/retry", "/api/webhooks/deliveries/{deliveryId}/redeliver"})
    public ResponseEntity<WebhookDeliveryLogResponse> retryDelivery(
            @PathVariable("deliveryId") Long deliveryId) {
        WebhookDeliveryLogResponse retried = webhookService.redeliver(deliveryId);
        return ResponseEntity.ok(retried);
    }

    @GetMapping({"/api/webhooks/retry-queue", "/api/projects/{projectId}/webhooks/retry-queue"})
    public ResponseEntity<List<WebhookDeliveryLogResponse>> getPendingRetries(
            @PathVariable(value = "projectId", required = false) Long projectId) {
        List<WebhookDeliveryLogResponse> pending = webhookService.getPendingRetries(projectId);
        return ResponseEntity.ok(pending);
    }

    @PostMapping({"/api/webhooks/retry-queue/process", "/api/webhooks/process-retries"})
    public ResponseEntity<WebhookRetryProcessResponse> processRetryQueue(
            @RequestParam(value = "asOf", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime asOf) {
        WebhookRetryProcessResponse response = webhookService.processRetryQueue(asOf);
        return ResponseEntity.ok(response);
    }
}
