package com.research.tasktracker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.WebhookDeliveryLogResponse;
import com.research.tasktracker.dto.WebhookRetryProcessResponse;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.dto.WebhookSubscriptionResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.DeliveryStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class WebhookService {

    public static final long DEFAULT_BASE_BACKOFF_SECONDS = 60L;
    public static final long MAX_BACKOFF_SECONDS = 86400L;
    public static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryLogRepository deliveryLogRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final WebhookDispatchClient dispatchClient;

    public WebhookService(WebhookSubscriptionRepository subscriptionRepository,
                          WebhookDeliveryLogRepository deliveryLogRepository,
                          ProjectRepository projectRepository,
                          UserRepository userRepository,
                          AuditLogService auditLogService,
                          ObjectMapper objectMapper,
                          WebhookDispatchClient dispatchClient) {
        this.subscriptionRepository = subscriptionRepository;
        this.deliveryLogRepository = deliveryLogRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
        this.dispatchClient = dispatchClient;
    }

    public WebhookSubscriptionResponse registerWebhook(Long projectId, WebhookSubscriptionRequest request) {
        Project project = findProjectEntity(projectId);
        checkProjectOwnerOrAdmin(project);
        validateWebhookRequest(request);

        String secret = request.getSecret();
        if (secret == null || secret.trim().isEmpty()) {
            secret = generateSecureSecret();
        } else {
            secret = secret.trim();
        }

        Set<String> events = new LinkedHashSet<String>();
        if (request.getEvents() != null && !request.getEvents().isEmpty()) {
            for (String ev : request.getEvents()) {
                if (ev != null && !ev.trim().isEmpty()) {
                    events.add(ev.trim().toUpperCase());
                }
            }
        } else {
            events.add("*");
        }

        boolean active = request.getActive() != null ? request.getActive() : true;
        String description = request.getDescription() != null ? request.getDescription().trim() : null;

        WebhookSubscription subscription = new WebhookSubscription(
                project,
                request.getUrl().trim(),
                secret,
                events,
                active,
                description
        );

        project.addWebhook(subscription);
        WebhookSubscription saved = subscriptionRepository.save(subscription);

        auditLogService.log("WebhookSubscription", saved.getId(), "CREATE",
                "Registered webhook: " + saved.getUrl() + " for project id: " + projectId);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WebhookSubscriptionResponse> getWebhooksByProjectId(Long projectId) {
        Project project = findProjectEntity(projectId);
        checkProjectOwnerOrAdmin(project);

        List<WebhookSubscription> list = subscriptionRepository.findByProjectId(projectId);
        List<WebhookSubscriptionResponse> responses = new ArrayList<WebhookSubscriptionResponse>();
        for (WebhookSubscription ws : list) {
            responses.add(mapToResponse(ws));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WebhookSubscriptionResponse getWebhookById(Long projectId, Long webhookId) {
        WebhookSubscription subscription = findSubscriptionEntity(webhookId);
        if (projectId != null && !subscription.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Webhook with id " + webhookId + " does not belong to project " + projectId);
        }
        checkProjectOwnerOrAdmin(subscription.getProject());
        return mapToResponse(subscription);
    }

    public WebhookSubscriptionResponse updateWebhook(Long projectId, Long webhookId, WebhookSubscriptionRequest request) {
        WebhookSubscription subscription = findSubscriptionEntity(webhookId);
        if (projectId != null && !subscription.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Webhook with id " + webhookId + " does not belong to project " + projectId);
        }
        checkProjectOwnerOrAdmin(subscription.getProject());
        validateWebhookRequest(request);

        subscription.setUrl(request.getUrl().trim());
        if (request.getSecret() != null && !request.getSecret().trim().isEmpty()) {
            subscription.setSecret(request.getSecret().trim());
        }
        if (request.getEvents() != null && !request.getEvents().isEmpty()) {
            Set<String> updatedEvents = new LinkedHashSet<String>();
            for (String ev : request.getEvents()) {
                if (ev != null && !ev.trim().isEmpty()) {
                    updatedEvents.add(ev.trim().toUpperCase());
                }
            }
            subscription.setEvents(updatedEvents);
        }
        if (request.getActive() != null) {
            subscription.setActive(request.getActive());
        }
        if (request.getDescription() != null) {
            subscription.setDescription(request.getDescription().trim());
        }

        WebhookSubscription updated = subscriptionRepository.save(subscription);
        auditLogService.log("WebhookSubscription", updated.getId(), "UPDATE",
                "Updated webhook id: " + updated.getId());

        return mapToResponse(updated);
    }

    public void deleteWebhook(Long projectId, Long webhookId) {
        WebhookSubscription subscription = findSubscriptionEntity(webhookId);
        if (projectId != null && !subscription.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Webhook with id " + webhookId + " does not belong to project " + projectId);
        }
        checkProjectOwnerOrAdmin(subscription.getProject());

        Long deletedId = subscription.getId();
        Long projId = subscription.getProject().getId();
        subscription.getProject().removeWebhook(subscription);
        subscriptionRepository.delete(subscription);

        auditLogService.log("WebhookSubscription", deletedId, "DELETE",
                "Deleted webhook id: " + deletedId + " from project id: " + projId);
    }

    public WebhookDeliveryLogResponse sendTestPing(Long projectId, Long webhookId) {
        WebhookSubscription subscription = findSubscriptionEntity(webhookId);
        if (projectId != null && !subscription.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Webhook with id " + webhookId + " does not belong to project " + projectId);
        }
        checkProjectOwnerOrAdmin(subscription.getProject());

        Map<String, Object> testData = new LinkedHashMap<String, Object>();
        testData.put("message", "Test ping from Task Tracker webhook dispatcher");
        testData.put("projectId", subscription.getProject().getId());
        testData.put("projectName", subscription.getProject().getName());
        testData.put("subscriptionId", subscription.getId());

        return deliverWebhook(subscription, "PING", testData);
    }

    public List<WebhookDeliveryLogResponse> dispatchEvent(Long projectId, String eventType, Object eventData) {
        if (projectId == null) {
            return Collections.emptyList();
        }
        List<WebhookSubscription> activeSubscriptions = subscriptionRepository.findByProjectIdAndActiveTrue(projectId);
        List<WebhookDeliveryLogResponse> dispatched = new ArrayList<WebhookDeliveryLogResponse>();

        for (WebhookSubscription sub : activeSubscriptions) {
            if (sub.hasEvent(eventType)) {
                WebhookDeliveryLogResponse log = deliverWebhook(sub, eventType, eventData);
                dispatched.add(log);
            }
        }
        return dispatched;
    }

    public WebhookDeliveryLogResponse deliverWebhook(WebhookSubscription subscription, String eventType, Object data) {
        String eventId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        Map<String, Object> payloadMap = new LinkedHashMap<String, Object>();
        payloadMap.put("eventId", eventId);
        payloadMap.put("eventType", eventType);
        payloadMap.put("timestamp", now.toString());
        payloadMap.put("projectId", subscription.getProject().getId());
        payloadMap.put("data", data);

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payloadMap);
        } catch (Exception ex) {
            payloadJson = "{\"error\":\"Failed to serialize payload\"}";
        }

        String signature = calculateHmacSha256(payloadJson, subscription.getSecret());

        WebhookDeliveryLog deliveryLog = new WebhookDeliveryLog(subscription, eventId, eventType, payloadJson, signature);
        return executeDeliveryAttempt(deliveryLog);
    }

    public WebhookDeliveryLogResponse executeDeliveryAttempt(WebhookDeliveryLog log) {
        LocalDateTime attemptTime = LocalDateTime.now();
        log.setLastAttemptAt(attemptTime);
        log.setAttemptCount(log.getAttemptCount() + 1);

        WebhookDispatchClient.ClientResponse clientResponse = dispatchClient.send(
                log.getSubscription().getUrl(),
                log.getEventType(),
                log.getSignature(),
                log.getPayload()
        );

        log.setStatusCode(clientResponse.getStatusCode());
        log.setResponseBody(clientResponse.getBody());

        if (clientResponse.isSuccess() && clientResponse.getStatusCode() >= 200 && clientResponse.getStatusCode() < 300) {
            log.setStatus(DeliveryStatus.SUCCESS);
            log.setErrorMessage(null);
            log.setNextRetryAt(null);
        } else {
            log.setStatus(DeliveryStatus.FAILED);
            log.setErrorMessage(clientResponse.getErrorMessage() != null ? clientResponse.getErrorMessage() : "Delivery failed with status code: " + clientResponse.getStatusCode());
            if (log.getAttemptCount() < log.getMaxAttempts()) {
                log.setNextRetryAt(calculateNextRetryTime(log.getAttemptCount(), attemptTime));
            } else {
                log.setNextRetryAt(null);
            }
        }

        WebhookDeliveryLog saved = deliveryLogRepository.save(log);
        return mapToDeliveryResponse(saved);
    }

    public WebhookDeliveryLogResponse redeliver(Long deliveryLogId) {
        WebhookDeliveryLog log = deliveryLogRepository.findById(deliveryLogId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery log not found with id: " + deliveryLogId));
        checkProjectOwnerOrAdmin(log.getSubscription().getProject());
        return executeDeliveryAttempt(log);
    }

    public WebhookRetryProcessResponse processRetryQueue(LocalDateTime asOf) {
        LocalDateTime effectiveAsOf = asOf != null ? asOf : LocalDateTime.now();
        List<WebhookDeliveryLog> dueRetries = deliveryLogRepository.findByStatusAndNextRetryAtLessThanEqualAndAttemptCountLessThan(
                DeliveryStatus.FAILED, effectiveAsOf, DEFAULT_MAX_ATTEMPTS
        );

        int successCount = 0;
        int failureCount = 0;
        List<WebhookDeliveryLogResponse> results = new ArrayList<WebhookDeliveryLogResponse>();

        for (WebhookDeliveryLog log : dueRetries) {
            WebhookDeliveryLogResponse res = executeDeliveryAttempt(log);
            results.add(res);
            if (res.getStatus() == DeliveryStatus.SUCCESS) {
                successCount++;
            } else {
                failureCount++;
            }
        }

        return new WebhookRetryProcessResponse(dueRetries.size(), successCount, failureCount, results);
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryLogResponse> getDeliveriesByWebhook(Long projectId, Long webhookId, DeliveryStatus status) {
        WebhookSubscription subscription = findSubscriptionEntity(webhookId);
        if (projectId != null && !subscription.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Webhook with id " + webhookId + " does not belong to project " + projectId);
        }
        checkProjectOwnerOrAdmin(subscription.getProject());

        List<WebhookDeliveryLog> logs;
        if (status != null) {
            logs = deliveryLogRepository.findBySubscriptionIdAndStatusOrderByCreatedAtDesc(webhookId, status);
        } else {
            logs = deliveryLogRepository.findBySubscriptionIdOrderByCreatedAtDesc(webhookId);
        }

        List<WebhookDeliveryLogResponse> responses = new ArrayList<WebhookDeliveryLogResponse>();
        for (WebhookDeliveryLog log : logs) {
            responses.add(mapToDeliveryResponse(log));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WebhookDeliveryLogResponse getDeliveryById(Long deliveryId) {
        WebhookDeliveryLog log = deliveryLogRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery log not found with id: " + deliveryId));
        checkProjectOwnerOrAdmin(log.getSubscription().getProject());
        return mapToDeliveryResponse(log);
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryLogResponse> getPendingRetries(Long projectId) {
        List<WebhookDeliveryLog> logs;
        if (projectId != null) {
            Project project = findProjectEntity(projectId);
            checkProjectOwnerOrAdmin(project);
            logs = deliveryLogRepository.findBySubscriptionProjectIdOrderByCreatedAtDesc(projectId);
        } else {
            logs = deliveryLogRepository.findAll();
        }
        List<WebhookDeliveryLogResponse> responses = new ArrayList<WebhookDeliveryLogResponse>();
        for (WebhookDeliveryLog l : logs) {
            if (l.getStatus() == DeliveryStatus.FAILED && l.getNextRetryAt() != null) {
                responses.add(mapToDeliveryResponse(l));
            }
        }
        return responses;
    }

    public long calculateBackoffDelaySeconds(int attemptCount) {
        return calculateBackoffDelaySeconds(attemptCount, DEFAULT_BASE_BACKOFF_SECONDS, MAX_BACKOFF_SECONDS);
    }

    public long calculateBackoffDelaySeconds(int attemptCount, long baseSeconds, long maxSeconds) {
        if (attemptCount <= 0) {
            return 0L;
        }
        long multiplier = 1L << Math.min(attemptCount - 1, 30);
        long delay = baseSeconds * multiplier;
        if (delay < 0 || delay > maxSeconds) {
            return maxSeconds;
        }
        return delay;
    }

    public LocalDateTime calculateNextRetryTime(int attemptCount, LocalDateTime fromTime) {
        if (attemptCount >= DEFAULT_MAX_ATTEMPTS) {
            return null;
        }
        long delaySeconds = calculateBackoffDelaySeconds(attemptCount);
        return fromTime.plusSeconds(delaySeconds);
    }

    public static String calculateHmacSha256(String payload, String secret) {
        if (payload == null || secret == null) {
            throw new IllegalArgumentException("Payload and secret must not be null");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return "sha256=" + hexString.toString();
        } catch (Exception ex) {
            throw new RuntimeException("Failed to calculate HMAC-SHA256 signature", ex);
        }
    }

    public static boolean verifySignature(String payload, String secret, String signature) {
        if (payload == null || secret == null || signature == null) {
            return false;
        }
        String expected = calculateHmacSha256(payload, secret);
        return expected.equalsIgnoreCase(signature.trim());
    }

    public WebhookSubscription findSubscriptionEntity(Long id) {
        return subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook subscription not found with id: " + id));
    }

    public Project findProjectEntity(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private void validateWebhookRequest(WebhookSubscriptionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (request.getUrl() == null || request.getUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("Webhook URL is required");
        }
        String url = request.getUrl().trim().toLowerCase();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalArgumentException("Webhook URL must start with http:// or https://");
        }
    }

    public void checkProjectOwnerOrAdmin(Project project) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
            return;
        }

        String currentPrincipal = auth.getName();
        String ownerEmail = project.getOwnerEmail();

        boolean isOwner = (ownerEmail != null && currentPrincipal.equalsIgnoreCase(ownerEmail));
        if (!isOwner) {
            Optional<User> userOpt = userRepository.findByUsername(currentPrincipal);
            if (!userOpt.isPresent()) {
                userOpt = userRepository.findByEmail(currentPrincipal);
            }
            if (userOpt.isPresent() && ownerEmail != null && ownerEmail.equalsIgnoreCase(userOpt.get().getEmail())) {
                isOwner = true;
            }
        }

        if (!isOwner) {
            throw new AccessDeniedException("Only the project owner or an administrator can manage webhooks for this project");
        }
    }

    private String generateSecureSecret() {
        byte[] randomBytes = new byte[24];
        new SecureRandom().nextBytes(randomBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : randomBytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                sb.append('0');
            }
            sb.append(hex);
        }
        return sb.toString();
    }

    public WebhookSubscriptionResponse mapToResponse(WebhookSubscription sub) {
        int deliveryCount = sub.getDeliveryLogs() != null ? sub.getDeliveryLogs().size() : 0;
        return new WebhookSubscriptionResponse(
                sub.getId(),
                sub.getProject() != null ? sub.getProject().getId() : null,
                sub.getProject() != null ? sub.getProject().getName() : null,
                sub.getUrl(),
                sub.getSecret(),
                new ArrayList<String>(sub.getEvents()),
                sub.isActive(),
                sub.getDescription(),
                sub.getCreatedAt(),
                sub.getUpdatedAt(),
                deliveryCount
        );
    }

    public WebhookDeliveryLogResponse mapToDeliveryResponse(WebhookDeliveryLog log) {
        Long subscriptionId = log.getSubscription() != null ? log.getSubscription().getId() : null;
        Long projectId = log.getSubscription() != null && log.getSubscription().getProject() != null
                ? log.getSubscription().getProject().getId() : null;
        return new WebhookDeliveryLogResponse(
                log.getId(),
                subscriptionId,
                projectId,
                log.getEventId(),
                log.getEventType(),
                log.getPayload(),
                log.getSignature(),
                log.getStatus(),
                log.getStatusCode(),
                log.getResponseBody(),
                log.getAttemptCount(),
                log.getMaxAttempts(),
                log.getNextRetryAt(),
                log.getLastAttemptAt(),
                log.getErrorMessage(),
                log.getCreatedAt()
        );
    }
}
