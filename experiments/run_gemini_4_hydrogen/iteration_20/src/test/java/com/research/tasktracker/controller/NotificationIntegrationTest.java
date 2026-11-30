package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SimulatedEmail;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.SimulatedEmailService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private SimulatedEmailService simulatedEmailService;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String aliceToken;
    private String bobToken;
    private Long projectId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        simulatedEmailService.clear();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "notif-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("notif-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        bobToken = registerAndGetToken("Bob", "bob@team.com", "bob123");

        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Event Project", "Notification tests"))))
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
    void assignTask_shouldPublishEventAndExecuteBothEmailAndInAppListeners() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Build Event Bus", "Spring events", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(5), null))))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        assertEquals(0, applicationEvents.stream(TaskAssignedEvent.class).count());
        assertEquals(0, simulatedEmailService.getSentEmails().size());
        assertEquals(0, notificationRepository.count());

        mockMvc.perform(patch("/api/tasks/" + taskId + "/assign")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignTaskRequest("alice@team.com"))))
                .andExpect(status().isOk());

        assertEquals(1, applicationEvents.stream(TaskAssignedEvent.class).count());
        TaskAssignedEvent event = applicationEvents.stream(TaskAssignedEvent.class).findFirst().orElseThrow();
        assertEquals(taskId, event.getTaskId());
        assertEquals("alice@team.com", event.getAssigneeEmail());

        List<SimulatedEmail> sentEmails = simulatedEmailService.getSentEmails();
        assertEquals(1, sentEmails.size());
        assertEquals("alice@team.com", sentEmails.get(0).getRecipient());
        assertEquals("TASK_ASSIGNED", sentEmails.get(0).getEventType());
        assertTrue(sentEmails.get(0).getSubject().contains("Build Event Bus"));

        List<Notification> stored = notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("alice@team.com");
        assertEquals(1, stored.size());
        assertEquals(NotificationType.TASK_ASSIGNED, stored.get(0).getType());
        assertEquals(taskId, stored.get(0).getTaskId());

        mockMvc.perform(get("/api/notifications/my")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].type", is("TASK_ASSIGNED")))
                .andExpect(jsonPath("$.content[0].read", is(false)));

        Long notificationId = stored.get(0).getId();
        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read", is(true)))
                .andExpect(jsonPath("$.readAt", notNullValue()));
    }

    @Test
    void createAndUpdateTaskWithAssigneeAndOverdue_shouldTriggerExpectedEvents() throws Exception {
        LocalDate today = LocalDate.now();
        MvcResult createResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Immediate Overdue", "Past due", TaskStatus.TODO, TaskPriority.URGENT, today.minusDays(2), "bob@team.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        assertEquals(1, applicationEvents.stream(TaskAssignedEvent.class).count());
        assertEquals(1, applicationEvents.stream(TaskOverdueEvent.class).count());
        assertEquals(2, simulatedEmailService.getSentEmailsForRecipient("bob@team.com").size());
        assertEquals(2, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("bob@team.com").size());

        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Immediate Overdue v2", "Reassigned", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, today.minusDays(2), "alice@team.com"))))
                .andExpect(status().isOk());

        assertEquals(2, applicationEvents.stream(TaskAssignedEvent.class).count());
        assertEquals(1, applicationEvents.stream(TaskOverdueEvent.class).count());
        assertEquals(1, simulatedEmailService.getSentEmailsForRecipient("alice@team.com").size());
    }

    @Test
    void overdueCheckEndpoint_shouldDetectFutureOverdueTasksAndNotify() throws Exception {
        LocalDate today = LocalDate.now();
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Due Soon", "Not yet overdue", TaskStatus.TODO, TaskPriority.HIGH, today.plusDays(2), "alice@team.com"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Unassigned Future", "No assignee", TaskStatus.TODO, TaskPriority.LOW, today.plusDays(3), null))))
                .andExpect(status().isCreated());

        assertEquals(0, applicationEvents.stream(TaskOverdueEvent.class).count());
        assertEquals(1, simulatedEmailService.getSentEmails().size());

        mockMvc.perform(post("/api/notifications/overdue-check")
                        .param("referenceDate", today.plusDays(5).toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueTasksFound", is(2)));

        assertEquals(2, applicationEvents.stream(TaskOverdueEvent.class).count());
        assertEquals(2, simulatedEmailService.getSentEmails().size());
        assertEquals(3, notificationRepository.count());

        mockMvc.perform(get("/api/notifications")
                        .param("type", "TASK_OVERDUE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));

        mockMvc.perform(get("/api/notifications/emails")
                        .param("recipientEmail", "alice@team.com")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void notificationEndpoints_authorizationAndErrorHandling() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Alice Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(4), "alice@team.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();
        Long aliceNotificationId = notificationRepository.findByTaskIdOrderByCreatedAtDesc(taskId).get(0).getId();

        mockMvc.perform(get("/api/notifications/my"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(get("/api/notifications/emails")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/notifications/overdue-check")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/notifications/" + aliceNotificationId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(patch("/api/notifications/" + aliceNotificationId + "/read")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(get("/api/notifications/" + aliceNotificationId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(aliceNotificationId.intValue())));

        mockMvc.perform(get("/api/notifications/999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/notifications")
                        .param("type", "INVALID_TYPE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/notifications/my")
                        .param("size", "101")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/notifications/my")
                        .param("sort", "invalidField,desc")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }
}
