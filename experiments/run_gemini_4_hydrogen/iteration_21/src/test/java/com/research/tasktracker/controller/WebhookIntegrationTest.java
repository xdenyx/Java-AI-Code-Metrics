package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateTaskStatusRequest;
import com.research.tasktracker.dto.UpdateWebhookActiveRequest;
import com.research.tasktracker.dto.WebhookDispatchResult;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WebhookEventType;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.WebhookDispatcher;
import com.research.tasktracker.service.WebhookSigningService;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private WebhookSigningService signingService;

    @Autowired
    private WebhookDeliveryLogRepository deliveryLogRepository;

    @Autowired
    private WebhookSubscriptionRepository subscriptionRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private WebhookDispatcher webhookDispatcher;

    private String adminToken;
    private String ownerToken;
    private String otherMemberToken;
    private Long projectId;

    @BeforeEach
    void setUp() throws Exception {
        reset(webhookDispatcher);
        rateLimiterService.clear();
        deliveryLogRepository.deleteAll();
        subscriptionRepository.deleteAll();
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "wh-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("wh-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        ownerToken = registerAndGetToken("Alice Owner", "alice@team.com", "alice123");
        otherMemberToken = registerAndGetToken("Bob Member", "bob@team.com", "bob123");

        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Webhook Project", "Events", "alice@team.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void webhookSubscriptionSigningDeliveryAndExponentialBackoffRetry_shouldWorkEndToEnd() throws Exception {
        when(webhookDispatcher.dispatch(any(), any(), any(), any(), any()))
                .thenReturn(WebhookDispatchResult.success(200, "{\"received\":true}"));

        WebhookSubscriptionRequest createSubReq = new WebhookSubscriptionRequest(
                "https://hooks.example.com/task-events",
                null,
                "Task lifecycle hook",
                EnumSet.of(WebhookEventType.TASK_CREATED, WebhookEventType.TASK_STATUS_CHANGED),
                true,
                2,
                10L
        );

        MvcResult subResult = mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createSubReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.url", is("https://hooks.example.com/task-events")))
                .andExpect(jsonPath("$.maxRetries", is(2)))
                .andExpect(jsonPath("$.initialBackoffSeconds", is(10)))
                .andReturn();

        Long webhookId = objectMapper.readTree(subResult.getResponse().getContentAsString()).get("id").asLong();
        String rawSecret = objectMapper.readTree(subResult.getResponse().getContentAsString()).get("secret").asText();
        assertTrue(rawSecret.startsWith("whsec_"));

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].secret", not(rawSecret)));

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks")
                        .header("Authorization", "Bearer " + otherMemberToken))
                .andExpect(status().isForbidden());

        TaskRequest taskReq = new TaskRequest("Webhook Task", "Verify dispatch", TaskStatus.TODO, TaskPriority.HIGH, null, null);
        MvcResult taskResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> signatureCaptor = ArgumentCaptor.forClass(String.class);
        verify(webhookDispatcher).dispatch(
                eq("https://hooks.example.com/task-events"),
                payloadCaptor.capture(),
                signatureCaptor.capture(),
                eq(WebhookEventType.TASK_CREATED),
                any()
        );
        assertTrue(signingService.verifySignature(rawSecret, payloadCaptor.getValue(), signatureCaptor.getValue()));

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks/" + webhookId + "/deliveries")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].status", is("DELIVERED")))
                .andExpect(jsonPath("$.content[0].attemptCount", is(1)));

        when(webhookDispatcher.dispatch(any(), any(), any(), any(), any()))
                .thenReturn(WebhookDispatchResult.failure(503, "Service Unavailable", "HTTP status 503"));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.IN_PROGRESS))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks/" + webhookId + "/deliveries")
                        .param("status", "RETRY_SCHEDULED")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].eventType", is("TASK_STATUS_CHANGED")))
                .andExpect(jsonPath("$.content[0].attemptCount", is(1)));

        mockMvc.perform(post("/api/webhooks/retry-due")
                        .header("Authorization", "Bearer " + otherMemberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/webhooks/retry-due")
                        .param("referenceTime", LocalDateTime.now().plusSeconds(15).toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueCount", is(1)))
                .andExpect(jsonPath("$.rescheduledCount", is(1)))
                .andExpect(jsonPath("$.deliveries[0].attemptCount", is(2)));

        when(webhookDispatcher.dispatch(any(), any(), any(), any(), any()))
                .thenReturn(WebhookDispatchResult.success(200, "{\"ok\":true}"));

        mockMvc.perform(post("/api/webhooks/retry-due")
                        .param("referenceTime", LocalDateTime.now().plusMinutes(5).toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueCount", is(1)))
                .andExpect(jsonPath("$.deliveredCount", is(1)))
                .andExpect(jsonPath("$.deliveries[0].status", is("DELIVERED")))
                .andExpect(jsonPath("$.deliveries[0].attemptCount", is(3)));

        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks/" + webhookId + "/rotate-secret")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret", not(rawSecret)));

        mockMvc.perform(patch("/api/projects/" + projectId + "/webhooks/" + webhookId + "/active")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateWebhookActiveRequest(false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(false)));

        mockMvc.perform(put("/api/projects/" + projectId + "/webhooks/" + webhookId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createSubReq)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/projects/" + projectId + "/webhooks/" + webhookId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNoContent());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("WebhookSubscription", webhookId);
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.CREATE));
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.DELETE));
        assertEquals(0, subscriptionRepository.count());
    }
}
