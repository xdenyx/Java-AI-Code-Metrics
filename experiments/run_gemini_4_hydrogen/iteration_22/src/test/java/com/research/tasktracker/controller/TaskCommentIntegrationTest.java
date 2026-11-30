package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SimulatedEmail;
import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.event.TaskCommentMentionedEvent;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class TaskCommentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private SimulatedEmailService simulatedEmailService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TaskCommentRepository taskCommentRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String aliceToken;
    private String bobToken;
    private String carolToken;
    private Long taskId;
    private Long secondTaskId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        simulatedEmailService.clear();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        taskCommentRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "comment-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("comment-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        bobToken = registerAndGetToken("Bob", "bob@team.com", "bob123");
        carolToken = registerAndGetToken("Carol Jones", "cjones@team.com", "carol123");

        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Comments Project", "Integration test"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

        taskId = createTask(projectId, "Implement Comments", aliceToken);
        secondTaskId = createTask(projectId, "Second Task", aliceToken);
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Long createTask(Long projectId, String title, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                title, "Details", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(5), null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void addAndRetrieveComments_withMentions_shouldTriggerInAppAndEmailNotifications() throws Exception {
        TaskCommentRequest request = new TaskCommentRequest(
                "Hey @bob and @carol.jones, please review! Also see dev@external.org and @nonexistent."
        );

        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.authorEmail", is("alice@team.com")))
                .andExpect(jsonPath("$.authorName", is("Alice")))
                .andExpect(jsonPath("$.content", is(request.getContent())))
                .andExpect(jsonPath("$.mentionedEmails", contains("bob@team.com", "cjones@team.com")))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.updatedAt", notNullValue()))
                .andReturn();

        Long commentId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(commentId.intValue())))
                .andExpect(jsonPath("$[0].mentionedEmails", hasSize(2)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + carolToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(commentId.intValue())));

        assertEquals(2, applicationEvents.stream(TaskCommentMentionedEvent.class).count());

        List<Notification> bobNotifications = notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("bob@team.com");
        assertEquals(1, bobNotifications.size());
        assertEquals(NotificationType.TASK_MENTIONED, bobNotifications.get(0).getType());
        assertEquals(taskId, bobNotifications.get(0).getTaskId());

        List<Notification> carolNotifications = notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("cjones@team.com");
        assertEquals(1, carolNotifications.size());
        assertEquals(NotificationType.TASK_MENTIONED, carolNotifications.get(0).getType());

        mockMvc.perform(get("/api/notifications/my")
                        .param("type", "TASK_MENTIONED")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].type", is("TASK_MENTIONED")));

        List<SimulatedEmail> sentEmails = simulatedEmailService.getSentEmails();
        assertEquals(2, sentEmails.size());
        assertEquals("TASK_MENTIONED", sentEmails.get(0).getEventType());
        assertEquals("TASK_MENTIONED", sentEmails.get(1).getEventType());
        assertTrue(sentEmails.get(0).getSubject().contains("Implement Comments"));

        List<AuditLog> commentLogs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("TaskComment", commentId);
        assertEquals(1, commentLogs.size());
        assertEquals(AuditAction.CREATE, commentLogs.get(0).getAction());
    }

    @Test
    void editComment_shouldUpdateTextAndOnlyNotifyNewlyMentionedUsers() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Initial note for @bob"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long commentId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        assertEquals(1, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("bob@team.com").size());
        assertEquals(0, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("cjones@team.com").size());

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Updated note for @bob and @cjones@team.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", is("Updated note for @bob and @cjones@team.com")))
                .andExpect(jsonPath("$.mentionedEmails", contains("bob@team.com", "cjones@team.com")));

        assertEquals(1, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("bob@team.com").size());
        assertEquals(1, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("cjones@team.com").size());
        assertEquals(2, applicationEvents.stream(TaskCommentMentionedEvent.class).count());

        mockMvc.perform(patch("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Edited via PATCH @bob"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", is("Edited via PATCH @bob")))
                .andExpect(jsonPath("$.mentionedEmails", contains("bob@team.com")));

        List<AuditLog> commentLogs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("TaskComment", commentId);
        assertEquals(3, commentLogs.size());
        assertEquals(AuditAction.UPDATE, commentLogs.get(1).getAction());
        assertEquals(AuditAction.UPDATE, commentLogs.get(2).getAction());
    }

    @Test
    void deleteComment_byAuthorAndAdmin_andCascadeOnTaskDelete_shouldWork() throws Exception {
        MvcResult c1Result = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("First comment"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long c1Id = objectMapper.readTree(c1Result.getResponse().getContentAsString()).get("id").asLong();

        MvcResult c2Result = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Second comment"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long c2Id = objectMapper.readTree(c2Result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/comments/" + c1Id)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments/" + c1Id)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/tasks/" + taskId + "/comments/" + c2Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Cascade comment @bob"))))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        assertEquals(0, taskCommentRepository.count());
    }

    @Test
    void commentEndpoints_authorizationValidationAndNotFound_shouldReturnExpectedErrors() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Alice comment"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long commentId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Unauth"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Bob edit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Admin edit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(delete("/api/tasks/" + taskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/99999/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Missing task"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks/99999/comments")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks/" + secondTaskId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
