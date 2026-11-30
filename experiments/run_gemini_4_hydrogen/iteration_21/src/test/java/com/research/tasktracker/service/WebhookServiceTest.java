package com.research.tasktracker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    @Mock
    private WebhookSubscriptionRepository subscriptionRepository;

    @Mock
    private WebhookDeliveryLogRepository deliveryLogRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private WebhookDispatcher webhookDispatcher;

    @Mock
    private AuditLogService auditLogService;

    private WebhookSigningService signingService;
    private WebhookService webhookService;
    private Project project;

    @BeforeEach
    void setUp() {
        signingService = new WebhookSigningService();
        webhookService = new WebhookService(
                subscriptionRepository,
                deliveryLogRepository,
                projectService,
                signingService,
                webhookDispatcher,
                auditLogService,
                new ObjectMapper()
        );
        project = new Project("Webhook Project", "Desc", "owner@team.com");
        project.setId(1L);
    }

    @Test
    void createSubscription_byOwnerOrAdmin_shouldGenerateSecretAndRecordAudit() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(subscriptionRepository.save(any(WebhookSubscription.class))).thenAnswer(inv -> {
            WebhookSubscription sub = inv.getArgument(0);
            sub.setId(10L);
            sub.setCreatedAt(LocalDateTime.now());
            sub.setUpdatedAt(LocalDateTime.now());
            return sub;
        });

        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest(
                "https://hooks.example.com/events",
                "CI hook",
                EnumSet.of(WebhookEventType.TASK_CREATED, WebhookEventType.TASK_STATUS_CHANGED)
        );
        WebhookSubscriptionResponse response = webhookService.createSubscription(1L, request, "OWNER@TEAM.COM", false);

        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals("https://hooks.example.com/events", response.getUrl());
        assertTrue(response.getSecret().startsWith("whsec_"));
        assertEquals(5, response.getMaxRetries());
        assertEquals(60L, response.getInitialBackoffSeconds());
        verify(auditLogService).record(eq("WebhookSubscription"), eq(10L), eq(AuditAction.CREATE), contains("hooks.example.com"));
    }

    @Test
    void createSubscription_byNonOwnerMemberOrInvalidUrl_shouldThrowExpectedException() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);

        WebhookSubscriptionRequest validReq = new WebhookSubscriptionRequest(
                "https://hooks.example.com/events",
                "Desc",
                EnumSet.of(WebhookEventType.TASK_CREATED)
        );
        assertThrows(AccessDeniedException.class,
                () -> webhookService.createSubscription(1L, validReq, "other@team.com", false));

        WebhookSubscriptionRequest ftpReq = new WebhookSubscriptionRequest(
                "ftp://hooks.example.com/events",
                "Bad scheme",
                EnumSet.of(WebhookEventType.TASK_CREATED)
        );
        assertThrows(IllegalArgumentException.class,
                () -> webhookService.createSubscription(1L, ftpReq, "owner@team.com", false));

        WebhookSubscriptionRequest emptyEventsReq = new WebhookSubscriptionRequest(
                "https://hooks.example.com/events",
                "No events",
                EnumSet.noneOf(WebhookEventType.class)
        );
        assertThrows(IllegalArgumentException.class,
                () -> webhookService.createSubscription(1L, emptyEventsReq, "owner@team.com", false));

        verify(subscriptionRepository, never()).save(any(WebhookSubscription.class));
    }

    @Test
    void exponentialBackoffCalculation_shouldDoublePerAttemptAndCapAtMax() {
        assertEquals(30L, webhookService.calculateBackoffSeconds(1, 30L));
        assertEquals(60L, webhookService.calculateBackoffSeconds(2, 30L));
        assertEquals(120L, webhookService.calculateBackoffSeconds(3, 30L));
        assertEquals(240L, webhookService.calculateBackoffSeconds(4, 30L));
        assertEquals(WebhookService.MAX_BACKOFF_SECONDS, webhookService.calculateBackoffSeconds(20, 60L));

        LocalDateTime base = LocalDateTime.of(2026, 10, 1, 12, 0, 0);
        assertEquals(base.plusSeconds(120L), webhookService.calculateNextRetryTime(base, 3, 30L));
    }

    @Test
    void handleDomainEvent_andRetryQueue_shouldSignPayloadScheduleBackoffAndDeadLetter() {
        WebhookSubscription sub = new WebhookSubscription(
                project,
                "https://hooks.example.com/events",
                "whsec_my_secret",
                "Test",
                EnumSet.of(WebhookEventType.TASK_CREATED),
                true,
                2,
                10L,
                "owner@team.com"
        );
        sub.setId(5L);

        when(subscriptionRepository.findByProjectIdAndActiveTrueOrderByIdAsc(1L))
                .thenReturn(Collections.singletonList(sub));
        when(deliveryLogRepository.save(any(WebhookDeliveryLog.class))).thenAnswer(inv -> {
            WebhookDeliveryLog log = inv.getArgument(0);
            if (log.getId() == null) {
                log.setId(100L);
                log.setCreatedAt(LocalDateTime.of(2026, 10, 1, 10, 0));
            }
            return log;
        });

        // Attempt 1 fails (500) -> RETRY_SCHEDULED with 10s backoff
        when(webhookDispatcher.dispatch(eq("https://hooks.example.com/events"), any(), any(), eq(WebhookEventType.TASK_CREATED), any()))
                .thenReturn(WebhookDispatchResult.failure(500, "Internal Error", "HTTP status 500"));

        LocalDateTime t0 = LocalDateTime.of(2026, 10, 1, 10, 0, 0);
        WebhookDomainEvent event = new WebhookDomainEvent(
                this, 1L, WebhookEventType.TASK_CREATED, "Task", 42L, Collections.singletonMap("taskId", 42L), t0);
        webhookService.handleDomainEvent(event);

        // Capture via repository find for retry
        WebhookDeliveryLog storedLog = new WebhookDeliveryLog(
                sub, 1L, WebhookEventType.TASK_CREATED, "evt-1", "{\"taskId\":42}",
                signingService.signPayload("whsec_my_secret", "{\"taskId\":42}"),
                WebhookDeliveryStatus.RETRY_SCHEDULED, 2
        );
        storedLog.setId(100L);
        storedLog.setAttemptCount(1);
        storedLog.setNextRetryAt(t0.plusSeconds(10));

        // Attempt 2 fails -> RETRY_SCHEDULED with 20s backoff
        when(deliveryLogRepository.findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAscIdAsc(
                eq(WebhookDeliveryStatus.RETRY_SCHEDULED), any()))
                .thenReturn(Collections.singletonList(storedLog));

        LocalDateTime t1 = t0.plusSeconds(10);
        WebhookRetryBatchResponse batch1 = webhookService.processDueRetries(t1);
        assertEquals(1, batch1.getDueCount());
        assertEquals(1, batch1.getRescheduledCount());
        assertEquals(2, storedLog.getAttemptCount());
        assertEquals(WebhookDeliveryStatus.RETRY_SCHEDULED, storedLog.getStatus());
        assertEquals(t1.plusSeconds(20), storedLog.getNextRetryAt());

        // Attempt 3 fails (exceeds maxRetries=2) -> DEAD_LETTER
        LocalDateTime t2 = t1.plusSeconds(20);
        WebhookRetryBatchResponse batch2 = webhookService.processDueRetries(t2);
        assertEquals(1, batch2.getDeadLetterCount());
        assertEquals(3, storedLog.getAttemptCount());
        assertEquals(WebhookDeliveryStatus.DEAD_LETTER, storedLog.getStatus());
        assertNull(storedLog.getNextRetryAt());

        // Manual retry succeeds -> DELIVERED
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(subscriptionRepository.findByIdAndProjectId(5L, 1L)).thenReturn(Optional.of(sub));
        when(deliveryLogRepository.findByIdAndSubscriptionId(100L, 5L)).thenReturn(Optional.of(storedLog));
        when(webhookDispatcher.dispatch(eq("https://hooks.example.com/events"), any(), any(), eq(WebhookEventType.TASK_CREATED), any()))
                .thenReturn(WebhookDispatchResult.success(200, "ok"));

        WebhookDeliveryLogResponse manualResp = webhookService.manualRetryDelivery(1L, 5L, 100L, "owner@team.com", false);
        assertEquals(WebhookDeliveryStatus.DELIVERED, manualResp.getStatus());
        assertEquals(200, manualResp.getHttpStatusCode());
        assertNotNull(manualResp.getDeliveredAt());

        // Retrying an already DELIVERED log throws IllegalArgumentException
        assertThrows(IllegalArgumentException.class,
                () -> webhookService.manualRetryDelivery(1L, 5L, 100L, "owner@team.com", false));
    }

    @Test
    void getSubscriptionById_whenMissing_shouldThrowResourceNotFoundException() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(subscriptionRepository.findByIdAndProjectId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> webhookService.getSubscriptionById(1L, 999L, "owner@team.com", false));
    }
}
