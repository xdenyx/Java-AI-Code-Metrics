package com.research.tasktracker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.WebhookDeliveryLogResponse;
import com.research.tasktracker.dto.WebhookDispatchResult;
import com.research.tasktracker.dto.WebhookRetryBatchResponse;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.dto.WebhookSubscriptionResponse;
import com.research.tasktracker.event.WebhookDomainEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookDeliveryStatus;
import com.research.tasktracker.model.WebhookEventType;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WebhookService {

    public static final int DEFAULT_MAX_RETRIES = 5;
    public static final long DEFAULT_INITIAL_BACKOFF_SECONDS = 60L;
    public static final long MAX_BACKOFF_SECONDS = 86400L;
    private static final int MAX_PAGE_SIZE = 100;

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryLogRepository deliveryLogRepository;
    private final ProjectService projectService;
    private final WebhookSigningService signingService;
    private final WebhookDispatcher webhookDispatcher;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    @Autowired
    public WebhookService(
            WebhookSubscriptionRepository subscriptionRepository,
            WebhookDeliveryLogRepository deliveryLogRepository,
            ProjectService projectService,
            WebhookSigningService signingService,
            WebhookDispatcher webhookDispatcher,
            AuditLogService auditLogService,
            ObjectMapper objectMapper) {
        this.subscriptionRepository = subscriptionRepository;
        this.deliveryLogRepository = deliveryLogRepository;
        this.projectService = projectService;
        this.signingService = signingService;
        this.webhookDispatcher = webhookDispatcher;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    public WebhookSubscriptionResponse createSubscription(
            Long projectId,
            WebhookSubscriptionRequest request,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        projectService.validateProjectNotArchived(project);
        validateSubscriptionRequest(request);

        String normalizedUrl = request.getUrl().trim();
        String secret = hasText(request.getSecret())
                ? request.getSecret().trim()
                : signingService.generateSecret();
        String description = hasText(request.getDescription()) ? request.getDescription().trim() : null;
        Set<WebhookEventType> events = new LinkedHashSet<>(request.getEvents());
        boolean active = request.getActive() == null || request.getActive();
        int maxRetries = request.getMaxRetries() != null ? request.getMaxRetries() : DEFAULT_MAX_RETRIES;
        long initialBackoff = request.getInitialBackoffSeconds() != null
                ? request.getInitialBackoffSeconds()
                : DEFAULT_INITIAL_BACKOFF_SECONDS;
        String createdBy = hasText(requesterEmail) ? requesterEmail.trim() : "SYSTEM";

        WebhookSubscription subscription = new WebhookSubscription(
                project,
                normalizedUrl,
                secret,
                description,
                events,
                active,
                maxRetries,
                initialBackoff,
                createdBy
        );
        WebhookSubscription saved = subscriptionRepository.save(subscription);
        if (project.getWebhookSubscriptions() != null) {
            project.getWebhookSubscriptions().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "WebhookSubscription",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Registered webhook url='" + saved.getUrl() + "' for projectId=" + projectId
                            + " with events=" + saved.getEvents()
            );
        }

        return mapSubscriptionToResponse(saved, true);
    }

    @Transactional(readOnly = true)
    public List<WebhookSubscriptionResponse> getSubscriptionsByProjectId(
            Long projectId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        List<WebhookSubscription> subscriptions = subscriptionRepository.findByProjectIdOrderByIdAsc(projectId);
        List<WebhookSubscriptionResponse> responses = new ArrayList<>();
        for (WebhookSubscription sub : subscriptions) {
            responses.add(mapSubscriptionToResponse(sub, false));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WebhookSubscriptionResponse getSubscriptionById(
            Long projectId,
            Long webhookId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);
        return mapSubscriptionToResponse(sub, false);
    }

    public WebhookSubscriptionResponse updateSubscription(
            Long projectId,
            Long webhookId,
            WebhookSubscriptionRequest request,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        projectService.validateProjectNotArchived(project);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);
        validateSubscriptionRequest(request);

        String oldUrl = sub.getUrl();
        sub.setUrl(request.getUrl().trim());
        if (hasText(request.getSecret())) {
            sub.setSecret(request.getSecret().trim());
        }
        sub.setDescription(hasText(request.getDescription()) ? request.getDescription().trim() : null);
        sub.setEvents(new LinkedHashSet<>(request.getEvents()));
        if (request.getActive() != null) {
            sub.setActive(request.getActive());
        }
        if (request.getMaxRetries() != null) {
            sub.setMaxRetries(request.getMaxRetries());
        }
        if (request.getInitialBackoffSeconds() != null) {
            sub.setInitialBackoffSeconds(request.getInitialBackoffSeconds());
        }
        sub.setUpdatedAt(LocalDateTime.now());
        WebhookSubscription updated = subscriptionRepository.save(sub);

        if (auditLogService != null) {
            auditLogService.record(
                    "WebhookSubscription",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated webhook url from '" + oldUrl + "' to '" + updated.getUrl()
                            + "', active=" + updated.isActive() + ", events=" + updated.getEvents()
            );
        }

        return mapSubscriptionToResponse(updated, false);
    }

    public WebhookSubscriptionResponse setSubscriptionActive(
            Long projectId,
            Long webhookId,
            boolean active,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        projectService.validateProjectNotArchived(project);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);

        sub.setActive(active);
        sub.setUpdatedAt(LocalDateTime.now());
        WebhookSubscription updated = subscriptionRepository.save(sub);

        if (auditLogService != null) {
            auditLogService.record(
                    "WebhookSubscription",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Set webhook active=" + active + " for projectId=" + projectId
            );
        }

        return mapSubscriptionToResponse(updated, false);
    }

    public WebhookSubscriptionResponse rotateSecret(
            Long projectId,
            Long webhookId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        projectService.validateProjectNotArchived(project);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);

        sub.setSecret(signingService.generateSecret());
        sub.setUpdatedAt(LocalDateTime.now());
        WebhookSubscription updated = subscriptionRepository.save(sub);

        if (auditLogService != null) {
            auditLogService.record(
                    "WebhookSubscription",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Rotated signing secret for webhook id=" + updated.getId()
            );
        }

        return mapSubscriptionToResponse(updated, true);
    }

    public void deleteSubscription(
            Long projectId,
            Long webhookId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        projectService.validateProjectNotArchived(project);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);

        String url = sub.getUrl();
        if (project.getWebhookSubscriptions() != null) {
            project.getWebhookSubscriptions().removeIf(w -> Objects.equals(w.getId(), webhookId));
        }
        subscriptionRepository.delete(sub);

        if (auditLogService != null) {
            auditLogService.record(
                    "WebhookSubscription",
                    webhookId,
                    AuditAction.DELETE,
                    "Deleted webhook url='" + url + "' from projectId=" + projectId
            );
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<WebhookDeliveryLogResponse> getDeliveryLogs(
            Long projectId,
            Long webhookId,
            WebhookDeliveryStatus status,
            Pageable pageable,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        findSubscriptionByIdAndProjectId(webhookId, projectId);

        Pageable effectivePageable = pageable != null ? pageable : PageRequest.of(0, 20);
        if (effectivePageable.isPaged() && effectivePageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_PAGE_SIZE);
        }

        Page<WebhookDeliveryLog> page = status != null
                ? deliveryLogRepository.findBySubscriptionIdAndStatusOrderByCreatedAtDescIdDesc(
                        webhookId, status, effectivePageable)
                : deliveryLogRepository.findBySubscriptionIdOrderByCreatedAtDescIdDesc(
                        webhookId, effectivePageable);

        List<WebhookDeliveryLogResponse> content = new ArrayList<>();
        for (WebhookDeliveryLog log : page.getContent()) {
            content.add(mapDeliveryLogToResponse(log));
        }
        return new PagedResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    @Transactional(readOnly = true)
    public WebhookDeliveryLogResponse getDeliveryLogById(
            Long projectId,
            Long webhookId,
            Long deliveryId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        findSubscriptionByIdAndProjectId(webhookId, projectId);
        WebhookDeliveryLog log = deliveryLogRepository.findByIdAndSubscriptionId(deliveryId, webhookId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Webhook delivery log not found with id: " + deliveryId + " for webhook id: " + webhookId));
        return mapDeliveryLogToResponse(log);
    }

    public WebhookDeliveryLogResponse manualRetryDelivery(
            Long projectId,
            Long webhookId,
            Long deliveryId,
            String requesterEmail,
            boolean isAdmin) {
        Project project = projectService.findProjectEntityById(projectId);
        enforceProjectOwnerOrAdmin(project, requesterEmail, isAdmin);
        WebhookSubscription sub = findSubscriptionByIdAndProjectId(webhookId, projectId);
        WebhookDeliveryLog log = deliveryLogRepository.findByIdAndSubscriptionId(deliveryId, webhookId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Webhook delivery log not found with id: " + deliveryId + " for webhook id: " + webhookId));
        if (log.getStatus() == WebhookDeliveryStatus.DELIVERED) {
            throw new IllegalArgumentException("Cannot retry a webhook delivery that is already DELIVERED");
        }
        WebhookDeliveryLog updated = attemptDelivery(sub, log, LocalDateTime.now());
        return mapDeliveryLogToResponse(updated);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleDomainEvent(WebhookDomainEvent event) {
        if (event == null || event.getProjectId() == null || event.getEventType() == null) {
            return;
        }
        List<WebhookSubscription> activeSubs = subscriptionRepository.findByProjectIdAndActiveTrueOrderByIdAsc(event.getProjectId());
        if (activeSubs == null || activeSubs.isEmpty()) {
            return;
        }

        LocalDateTime now = event.getOccurredAt() != null ? event.getOccurredAt() : LocalDateTime.now();
        for (WebhookSubscription sub : activeSubs) {
            if (sub == null || !sub.isActive() || sub.getEvents() == null || !sub.getEvents().contains(event.getEventType())) {
                continue;
            }
            String eventId = UUID.randomUUID().toString();
            String payload = serializeEventPayload(eventId, event);
            String signature = signingService.signPayload(sub.getSecret(), payload);

            WebhookDeliveryLog log = new WebhookDeliveryLog(
                    sub,
                    event.getProjectId(),
                    event.getEventType(),
                    eventId,
                    payload,
                    signature,
                    WebhookDeliveryStatus.PENDING,
                    sub.getMaxRetries()
            );
            WebhookDeliveryLog saved = deliveryLogRepository.save(log);
            attemptDelivery(sub, saved, now);
        }
    }

    public WebhookRetryBatchResponse processDueRetries() {
        return processDueRetries(LocalDateTime.now());
    }

    public WebhookRetryBatchResponse processDueRetries(LocalDateTime referenceTime) {
        LocalDateTime effectiveTime = referenceTime != null ? referenceTime : LocalDateTime.now();
        List<WebhookDeliveryLog> dueLogs = deliveryLogRepository
                .findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAscIdAsc(
                        WebhookDeliveryStatus.RETRY_SCHEDULED, effectiveTime);
        if (dueLogs == null) {
            dueLogs = new ArrayList<>();
        }

        int delivered = 0;
        int rescheduled = 0;
        int deadLetter = 0;
        List<WebhookDeliveryLogResponse> responses = new ArrayList<>();

        for (WebhookDeliveryLog log : dueLogs) {
            if (log == null || log.getSubscription() == null) {
                continue;
            }
            WebhookSubscription sub = log.getSubscription();
            if (!sub.isActive()) {
                log.setStatus(WebhookDeliveryStatus.DEAD_LETTER);
                log.setErrorMessage("Webhook subscription is inactive");
                log.setNextRetryAt(null);
                WebhookDeliveryLog saved = deliveryLogRepository.save(log);
                deadLetter++;
                responses.add(mapDeliveryLogToResponse(saved));
                continue;
            }

            WebhookDeliveryLog updated = attemptDelivery(sub, log, effectiveTime);
            if (updated.getStatus() == WebhookDeliveryStatus.DELIVERED) {
                delivered++;
            } else if (updated.getStatus() == WebhookDeliveryStatus.RETRY_SCHEDULED) {
                rescheduled++;
            } else if (updated.getStatus() == WebhookDeliveryStatus.DEAD_LETTER) {
                deadLetter++;
            }
            responses.add(mapDeliveryLogToResponse(updated));
        }

        return new WebhookRetryBatchResponse(
                effectiveTime,
                dueLogs.size(),
                delivered,
                rescheduled,
                deadLetter,
                responses
        );
    }

    public long calculateBackoffSeconds(int attemptCount, long initialBackoffSeconds) {
        long base = Math.max(1L, initialBackoffSeconds);
        int exponent = Math.max(0, attemptCount - 1);
        if (exponent >= 30) {
            return MAX_BACKOFF_SECONDS;
        }
        long multiplier = 1L << exponent;
        if (base > MAX_BACKOFF_SECONDS / multiplier) {
            return MAX_BACKOFF_SECONDS;
        }
        return Math.min(MAX_BACKOFF_SECONDS, base * multiplier);
    }

    public LocalDateTime calculateNextRetryTime(LocalDateTime failedAt, int attemptCount, long initialBackoffSeconds) {
        LocalDateTime baseTime = failedAt != null ? failedAt : LocalDateTime.now();
        long delaySeconds = calculateBackoffSeconds(attemptCount, initialBackoffSeconds);
        return baseTime.plusSeconds(delaySeconds);
    }

    private WebhookDeliveryLog attemptDelivery(WebhookSubscription sub, WebhookDeliveryLog log, LocalDateTime attemptTime) {
        int nextAttempt = log.getAttemptCount() + 1;
        log.setAttemptCount(nextAttempt);
        log.setLastAttemptAt(attemptTime);

        WebhookDispatchResult result = webhookDispatcher.dispatch(
                sub.getUrl(),
                log.getPayload(),
                log.getSignature(),
                log.getEventType(),
                log.getEventId()
        );

        log.setHttpStatusCode(result != null ? result.getHttpStatusCode() : null);
        log.setResponseBody(result != null ? truncate(result.getResponseBody(), 2000) : null);

        if (result != null && result.isSuccess()) {
            log.setStatus(WebhookDeliveryStatus.DELIVERED);
            log.setErrorMessage(null);
            log.setNextRetryAt(null);
            log.setDeliveredAt(attemptTime);
        } else {
            String errorMsg = (result != null && hasText(result.getErrorMessage()))
                    ? truncate(result.getErrorMessage(), 1000)
                    : "Webhook delivery failed";
            log.setErrorMessage(errorMsg);
            if (nextAttempt <= log.getMaxRetries()) {
                log.setStatus(WebhookDeliveryStatus.RETRY_SCHEDULED);
                log.setNextRetryAt(calculateNextRetryTime(attemptTime, nextAttempt, sub.getInitialBackoffSeconds()));
            } else {
                log.setStatus(WebhookDeliveryStatus.DEAD_LETTER);
                log.setNextRetryAt(null);
            }
        }
        return deliveryLogRepository.save(log);
    }

    private String serializeEventPayload(String eventId, WebhookDomainEvent event) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", event.getEventType().name());
        envelope.put("projectId", event.getProjectId());
        envelope.put("entityType", event.getEntityType());
        envelope.put("entityId", event.getEntityId());
        envelope.put("occurredAt", event.getOccurredAt() != null ? event.getOccurredAt().toString() : LocalDateTime.now().toString());
        envelope.put("data", event.getData());
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize webhook payload", ex);
        }
    }

    private void enforceProjectOwnerOrAdmin(Project project, String requesterEmail, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        if (hasText(requesterEmail) && hasText(project.getOwnerEmail())
                && project.getOwnerEmail().trim().equalsIgnoreCase(requesterEmail.trim())) {
            return;
        }
        throw new AccessDeniedException("Only the project owner or an admin can manage webhooks for this project");
    }

    private void validateSubscriptionRequest(WebhookSubscriptionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Webhook subscription request is required");
        }
        if (!hasText(request.getUrl())) {
            throw new IllegalArgumentException("Webhook URL is required");
        }
        String trimmedUrl = request.getUrl().trim();
        if (trimmedUrl.length() > 1000) {
            throw new IllegalArgumentException("Webhook URL must not exceed 1000 characters");
        }
        validateHttpUrl(trimmedUrl);

        if (request.getEvents() == null || request.getEvents().isEmpty()) {
            throw new IllegalArgumentException("At least one webhook event type is required");
        }
        for (WebhookEventType eventType : request.getEvents()) {
            if (eventType == null) {
                throw new IllegalArgumentException("Webhook event types must not contain null");
            }
        }
        if (request.getMaxRetries() != null && (request.getMaxRetries() < 0 || request.getMaxRetries() > 20)) {
            throw new IllegalArgumentException("Max retries must be between 0 and 20");
        }
        if (request.getInitialBackoffSeconds() != null
                && (request.getInitialBackoffSeconds() < 1 || request.getInitialBackoffSeconds() > 3600)) {
            throw new IllegalArgumentException("Initial backoff seconds must be between 1 and 3600");
        }
    }

    private void validateHttpUrl(String rawUrl) {
        try {
            URI uri = new URI(rawUrl);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("Webhook URL must use http or https scheme");
            }
            if (host == null || host.trim().isEmpty()) {
                throw new IllegalArgumentException("Webhook URL must contain a valid host");
            }
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("Webhook URL is invalid: " + ex.getMessage());
        }
    }

    private WebhookSubscription findSubscriptionByIdAndProjectId(Long webhookId, Long projectId) {
        return subscriptionRepository.findByIdAndProjectId(webhookId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Webhook subscription not found with id: " + webhookId + " for project id: " + projectId));
    }

    private WebhookSubscriptionResponse mapSubscriptionToResponse(WebhookSubscription sub, boolean includeRawSecret) {
        Long projectId = sub.getProject() != null ? sub.getProject().getId() : null;
        String secretValue = includeRawSecret ? sub.getSecret() : signingService.maskSecret(sub.getSecret());
        return new WebhookSubscriptionResponse(
                sub.getId(),
                projectId,
                sub.getUrl(),
                secretValue,
                sub.getDescription(),
                sub.getEvents(),
                sub.isActive(),
                sub.getMaxRetries(),
                sub.getInitialBackoffSeconds(),
                sub.getCreatedBy(),
                sub.getCreatedAt(),
                sub.getUpdatedAt()
        );
    }

    private WebhookDeliveryLogResponse mapDeliveryLogToResponse(WebhookDeliveryLog log) {
        Long subscriptionId = log.getSubscription() != null ? log.getSubscription().getId() : null;
        return new WebhookDeliveryLogResponse(
                log.getId(),
                subscriptionId,
                log.getProjectId(),
                log.getEventType(),
                log.getEventId(),
                log.getPayload(),
                log.getSignature(),
                log.getStatus(),
                log.getAttemptCount(),
                log.getMaxRetries(),
                log.getHttpStatusCode(),
                log.getResponseBody(),
                log.getErrorMessage(),
                log.getNextRetryAt(),
                log.getLastAttemptAt(),
                log.getDeliveredAt(),
                log.getCreatedAt()
        );
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}