package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.WebhookDeliveryLogResponse;
import com.research.tasktracker.dto.WebhookRetryProcessResponse;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.dto.WebhookSubscriptionResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.DeliveryStatus;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "owner@corp.com", roles = {"MEMBER"})
public class WebhookServiceTest {

    @Autowired
    private WebhookService webhookService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private AuthService authService;

    @Autowired
    private WebhookDispatchClient dispatchClient;

    private Long projectId;
    private final String ownerEmail = "owner@corp.com";

    @BeforeEach
    public void setup() {
        dispatchClient.reset();

        try {
            authService.register(new RegisterRequest("project_owner_user", ownerEmail, "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("other_member_user", "other_member@corp.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        ProjectRequest projectRequest = new ProjectRequest("Webhook Test Project", "Testing webhooks and retries", ownerEmail);
        ProjectResponse project = projectService.createProject(projectRequest);
        this.projectId = project.getId();
    }

    @AfterEach
    public void tearDown() {
        dispatchClient.reset();
    }

    @Test
    public void testRegisterWebhookSubscriptionSuccess() {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest(
                "https://example.com/api/webhook",
                "super-secret-key-123",
                Arrays.asList("TASK_CREATED", "TASK_STATUS_CHANGED"),
                true,
                "Main deployment hook"
        );

        WebhookSubscriptionResponse response = webhookService.registerWebhook(projectId, request);

        assertNotNull(response.getId());
        assertEquals(projectId, response.getProjectId());
        assertEquals("https://example.com/api/webhook", response.getUrl());
        assertEquals("super-secret-key-123", response.getSecret());
        assertEquals(2, response.getEvents().size());
        assertTrue(response.getEvents().contains("TASK_CREATED"));
        assertTrue(response.getEvents().contains("TASK_STATUS_CHANGED"));
        assertTrue(response.isActive());
        assertEquals("Main deployment hook", response.getDescription());
        assertNotNull(response.getCreatedAt());
    }

    @Test
    public void testRegisterWebhookAutoGeneratesSecretWhenOmitted() {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest("https://example.com/events");

        WebhookSubscriptionResponse response = webhookService.registerWebhook(projectId, request);

        assertNotNull(response.getSecret());
        assertFalse(response.getSecret().trim().isEmpty());
        assertTrue(response.getSecret().length() >= 16);
        assertTrue(response.getEvents().contains("*"));
    }

    @Test
    public void testRegisterWebhookInvalidUrlThrowsException() {
        WebhookSubscriptionRequest badUrlReq = new WebhookSubscriptionRequest("ftp://invalid-protocol.com/webhook");
        assertThrows(IllegalArgumentException.class, () -> webhookService.registerWebhook(projectId, badUrlReq));

        WebhookSubscriptionRequest missingUrlReq = new WebhookSubscriptionRequest("");
        assertThrows(IllegalArgumentException.class, () -> webhookService.registerWebhook(projectId, missingUrlReq));
    }

    @Test
    public void testNonProjectOwnerCannotManageWebhooksThrowsAccessDenied() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("other_member@corp.com", "password", List.of(new SimpleGrantedAuthority("ROLE_MEMBER")))
        );

        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/hook");
        assertThrows(AccessDeniedException.class, () -> webhookService.registerWebhook(projectId, req));
    }

    @Test
    public void testAdminCanManageWebhooksEvenIfNotProjectOwner() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
        );

        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/admin-hook");
        WebhookSubscriptionResponse res = webhookService.registerWebhook(projectId, req);
        assertNotNull(res.getId());
    }

    @Test
    public void testHmacSha256SignatureGenerationAndVerification() {
        String payload = "{\"eventId\":\"123\",\"eventType\":\"TASK_CREATED\"}";
        String secret = "test-secret-key-xyz";

        String signature = WebhookService.calculateHmacSha256(payload, secret);
        assertNotNull(signature);
        assertTrue(signature.startsWith("sha256="));
        assertEquals(71, signature.length()); // "sha256=" (7) + 64 hex chars = 71

        assertTrue(WebhookService.verifySignature(payload, secret, signature));
        assertFalse(WebhookService.verifySignature(payload, "different-secret", signature));
        assertFalse(WebhookService.verifySignature("tampered-payload", secret, signature));
    }

    @Test
    public void testSendTestPingLogsSuccessfulDelivery() {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/live-hook");
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);

        WebhookDeliveryLogResponse log = webhookService.sendTestPing(projectId, sub.getId());

        assertNotNull(log.getId());
        assertEquals(sub.getId(), log.getSubscriptionId());
        assertEquals("PING", log.getEventType());
        assertEquals(DeliveryStatus.SUCCESS, log.getStatus());
        assertEquals(200, log.getStatusCode());
        assertEquals(1, log.getAttemptCount());
        assertNull(log.getNextRetryAt());
        assertNotNull(log.getSignature());
        assertTrue(log.getSignature().startsWith("sha256="));
    }

    @Test
    public void testTaskCreationTriggersWebhookForSubscribedEvents() {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest(
                "https://example.com/task-events",
                "secret-123",
                List.of("TASK_CREATED")
        );
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);

        taskService.createTask(projectId, new TaskRequest("Webhook Test Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), "dev@corp.com"));

        List<WebhookDeliveryLogResponse> deliveries = webhookService.getDeliveriesByWebhook(projectId, sub.getId(), null);
        assertEquals(1, deliveries.size());
        assertEquals("TASK_CREATED", deliveries.get(0).getEventType());
        assertTrue(deliveries.get(0).getPayload().contains("Webhook Test Task"));
    }

    @Test
    public void testInactiveWebhookDoesNotReceiveEvents() {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest(
                "https://example.com/inactive",
                "secret",
                List.of("TASK_CREATED"),
                false,
                "Disabled hook"
        );
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);

        taskService.createTask(projectId, new TaskRequest("Ignore Task", "Desc", TaskStatus.TODO, null, null));

        List<WebhookDeliveryLogResponse> deliveries = webhookService.getDeliveriesByWebhook(projectId, sub.getId(), null);
        assertTrue(deliveries.isEmpty());
    }

    @Test
    public void testExponentialBackoffCalculation() {
        // Base = 60s
        assertEquals(0L, webhookService.calculateBackoffDelaySeconds(0));
        assertEquals(60L, webhookService.calculateBackoffDelaySeconds(1)); // 60 * 2^0 = 60s
        assertEquals(120L, webhookService.calculateBackoffDelaySeconds(2)); // 60 * 2^1 = 120s
        assertEquals(240L, webhookService.calculateBackoffDelaySeconds(3)); // 60 * 2^2 = 240s
        assertEquals(480L, webhookService.calculateBackoffDelaySeconds(4)); // 60 * 2^3 = 480s

        LocalDateTime baseTime = LocalDateTime.of(2025, 1, 1, 12, 0, 0);
        LocalDateTime nextTime = webhookService.calculateNextRetryTime(1, baseTime);
        assertEquals(baseTime.plusSeconds(60), nextTime);

        // Maximum attempts reached (5) -> no further retries
        assertNull(webhookService.calculateNextRetryTime(5, baseTime));
    }

    @Test
    public void testFailedDeliverySchedulesRetryAndProcessQueue() {
        // Register a webhook with URL that triggers simulation failure
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/webhook-fail");
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);

        WebhookDeliveryLogResponse failedLog = webhookService.sendTestPing(projectId, sub.getId());

        assertEquals(DeliveryStatus.FAILED, failedLog.getStatus());
        assertEquals(500, failedLog.getStatusCode());
        assertEquals(1, failedLog.getAttemptCount());
        assertNotNull(failedLog.getNextRetryAt());

        // Verify pending retry queue
        List<WebhookDeliveryLogResponse> pending = webhookService.getPendingRetries(projectId);
        assertEquals(1, pending.size());
        assertEquals(failedLog.getId(), pending.get(0).getId());

        // Change client behavior to succeed on next attempt
        dispatchClient.setCustomDispatcher(url -> new WebhookDispatchClient.ClientResponse(200, "{\"retry\":\"success\"}", true, null));

        // Process retry queue as of future time
        LocalDateTime future = LocalDateTime.now().plusMinutes(5);
        WebhookRetryProcessResponse processRes = webhookService.processRetryQueue(future);

        assertEquals(1, processRes.getProcessedCount());
        assertEquals(1, processRes.getSuccessCount());
        assertEquals(0, processRes.getFailureCount());

        WebhookDeliveryLogResponse reloaded = webhookService.getDeliveryById(failedLog.getId());
        assertEquals(DeliveryStatus.SUCCESS, reloaded.getStatus());
        assertEquals(200, reloaded.getStatusCode());
        assertEquals(2, reloaded.getAttemptCount());
        assertNull(reloaded.getNextRetryAt());
    }

    @Test
    public void testManualRedeliveryEndpoint() {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/webhook-timeout");
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);

        WebhookDeliveryLogResponse initial = webhookService.sendTestPing(projectId, sub.getId());
        assertEquals(DeliveryStatus.FAILED, initial.getStatus());

        dispatchClient.setCustomDispatcher(url -> new WebhookDispatchClient.ClientResponse(200, "ok", true, null));

        WebhookDeliveryLogResponse redelivered = webhookService.redeliver(initial.getId());
        assertEquals(DeliveryStatus.SUCCESS, redelivered.getStatus());
        assertEquals(2, redelivered.getAttemptCount());
    }

    @Test
    public void testDeleteWebhookRemovesSubscriptionAndDeliveries() {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://example.com/to-delete");
        WebhookSubscriptionResponse sub = webhookService.registerWebhook(projectId, req);
        webhookService.sendTestPing(projectId, sub.getId());

        webhookService.deleteWebhook(projectId, sub.getId());

        assertThrows(ResourceNotFoundException.class, () -> webhookService.getWebhookById(projectId, sub.getId()));
    }
}
