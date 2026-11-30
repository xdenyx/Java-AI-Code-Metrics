package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.IdempotencyRecordRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.RateLimiterService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.rate-limit.task-creation.max-requests=3",
        "app.rate-limit.task-creation.window-seconds=60",
        "app.rate-limit.comment-creation.max-requests=2",
        "app.rate-limit.comment-creation.window-seconds=60"
})
@AutoConfigureMockMvc
class RateLimitAndIdempotencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private TaskCommentRepository taskCommentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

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
        idempotencyRecordRepository.deleteAll();
        taskCommentRepository.deleteAll();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "rl-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("rl-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        bobToken = registerAndGetToken("Bob", "bob@team.com", "bob123");

        MvcResult projRes = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("RateLimit Project", "Desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asLong();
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
    void perUserRateLimiting_onTaskAndCommentCreation_shouldReturn429AndIsolateUsers() throws Exception {
        TaskRequest taskReq = new TaskRequest("Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null);

        // Alice can create up to 3 tasks
        Long aliceTaskId = null;
        for (int i = 1; i <= 3; i++) {
            MvcResult res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                            .header("Authorization", "Bearer " + aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(taskReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            aliceTaskId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        }

        // 4th task creation by Alice -> 429 Too Many Requests with Retry-After header
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status", is(429)));

        // Subtask creation also counts against task creation limit for Alice
        mockMvc.perform(post("/api/tasks/" + aliceTaskId + "/subtasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status", is(429)));

        // Bob still has his full task creation quota
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated());

        // Alice still has her comment creation quota (2 requests)
        TaskCommentRequest commentReq = new TaskCommentRequest("Nice work");
        for (int i = 1; i <= 2; i++) {
            mockMvc.perform(post("/api/tasks/" + aliceTaskId + "/comments")
                            .header("Authorization", "Bearer " + aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(commentReq)))
                    .andExpect(status().isCreated());
        }

        // 3rd comment by Alice -> 429 Too Many Requests
        mockMvc.perform(post("/api/tasks/" + aliceTaskId + "/comments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status", is(429)));

        // Bob can still comment
        mockMvc.perform(post("/api/tasks/" + aliceTaskId + "/comments")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isCreated());
    }

    @Test
    void idempotencyKey_onPostRequests_shouldPreventDuplicatesAndValidatePayloadAndExpiry() throws Exception {
        TaskRequest taskReq = new TaskRequest("Idempotent Task", "Only created once", TaskStatus.TODO, TaskPriority.HIGH, null, null);
        String bodyJson = objectMapper.writeValueAsString(taskReq);

        // 1. First POST with Idempotency-Key creates task
        MvcResult firstRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .header("Idempotency-Key", "task-key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Idempotent Task")))
                .andReturn();
        Long createdTaskId = objectMapper.readTree(firstRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Replay with same Idempotency-Key & payload returns exact same response without creating duplicate or consuming rate limit
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                            .header("Authorization", "Bearer " + aliceToken)
                            .header("Idempotency-Key", "task-key-123")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bodyJson))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("X-Idempotency-Replayed", "true"))
                    .andExpect(jsonPath("$.id", is(createdTaskId.intValue())))
                    .andExpect(jsonPath("$.title", is("Idempotent Task")));
        }
        assertEquals(1, taskRepository.count());

        // 3. Reusing same Idempotency-Key with different payload -> 409 Conflict
        TaskRequest differentReq = new TaskRequest("Different Task", "Mismatch", TaskStatus.TODO, TaskPriority.LOW, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .header("Idempotency-Key", "task-key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(differentReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
        assertEquals(1, taskRepository.count());

        // 4. Same Idempotency-Key by a different user (Bob) creates Bob's own task
        MvcResult bobRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + bobToken)
                        .header("Idempotency-Key", "task-key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyJson))
                .andExpect(status().isCreated())
                .andReturn();
        Long bobTaskId = objectMapper.readTree(bobRes.getResponse().getContentAsString()).get("id").asLong();
        assertNotEquals(createdTaskId, bobTaskId);
        assertEquals(2, taskRepository.count());

        // 5. Blank Idempotency-Key -> 400 Bad Request
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .header("Idempotency-Key", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // 6. Expired idempotency record (> 24 hours) allows new creation
        IdempotencyRecord record = idempotencyRecordRepository
                .findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
                        "alice@team.com", "POST", "/api/projects/" + projectId + "/tasks", "task-key-123")
                .orElseThrow();
        record.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        idempotencyRecordRepository.save(record);

        MvcResult afterExpiry = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .header("Idempotency-Key", "task-key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyJson))
                .andExpect(status().isCreated())
                .andReturn();
        Long newTaskId = objectMapper.readTree(afterExpiry.getResponse().getContentAsString()).get("id").asLong();
        assertNotEquals(createdTaskId, newTaskId);
        assertEquals(3, taskRepository.count());
    }

    @Test
    void idempotencyKey_onProjectAndCommentCreation_shouldWorkAndNotCacheFailedRequests() throws Exception {
        // Failed request (400) should NOT be cached under Idempotency-Key
        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "proj-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("", "Invalid blank name"))))
                .andExpect(status().isBadRequest());

        // Retrying with same key and valid payload succeeds
        MvcResult projRes = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "proj-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Idempotent Project", "Valid"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long newProjId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asLong();

        // Replaying project creation returns same project
        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", "proj-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Idempotent Project", "Valid"))))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.id", is(newProjId.intValue())));
    }
}