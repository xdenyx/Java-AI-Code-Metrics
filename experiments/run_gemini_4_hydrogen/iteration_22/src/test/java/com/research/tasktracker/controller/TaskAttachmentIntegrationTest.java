package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskAttachmentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskAttachmentRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.TaskAttachmentService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TaskAttachmentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private TaskAttachmentRepository taskAttachmentRepository;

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
    private Long projectAId;
    private Long projectBId;
    private Long taskA1Id;
    private Long taskA2Id;
    private Long taskB1Id;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        taskAttachmentRepository.deleteAll();
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "att-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("att-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        bobToken = registerAndGetToken("Bob", "bob@team.com", "bob123");

        projectAId = createProject("Project Alpha");
        projectBId = createProject("Project Beta");

        taskA1Id = createTask(projectAId, "Task A1", aliceToken);
        taskA2Id = createTask(projectAId, "Task A2", bobToken);
        taskB1Id = createTask(projectBId, "Task B1", aliceToken);
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Long createProject(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Attachment test project"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long projectId, String title, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                title, "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(5), null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void uploadRetrieveDeleteAndCascadeAttachments_shouldWorkEndToEnd() throws Exception {
        TaskAttachmentRequest req = new TaskAttachmentRequest(
                "design-doc.pdf",
                102400L,
                "application/pdf",
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        );

        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskA1Id.intValue())))
                .andExpect(jsonPath("$.projectId", is(projectAId.intValue())))
                .andExpect(jsonPath("$.filename", is("design-doc.pdf")))
                .andExpect(jsonPath("$.size", is(102400)))
                .andExpect(jsonPath("$.mimeType", is("application/pdf")))
                .andExpect(jsonPath("$.checksum", is("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")))
                .andExpect(jsonPath("$.uploader", is("alice@team.com")))
                .andExpect(jsonPath("$.uploaderName", is("Alice")))
                .andExpect(jsonPath("$.uploadedAt", notNullValue()))
                .andReturn();
        Long attId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(attId.intValue())));

        mockMvc.perform(get("/api/tasks/" + taskA1Id + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filename", is("design-doc.pdf")));

        mockMvc.perform(get("/api/projects/" + projectAId + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/storage-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectAId.intValue())))
                .andExpect(jsonPath("$.totalAttachmentCount", is(1)))
                .andExpect(jsonPath("$.totalUsedBytes", is(102400)))
                .andExpect(jsonPath("$.maxProjectStorageBytes", is((int) TaskAttachmentService.MAX_PROJECT_STORAGE_BYTES)))
                .andExpect(jsonPath("$.remainingBytes", is((int) (TaskAttachmentService.MAX_PROJECT_STORAGE_BYTES - 102400L))))
                .andExpect(jsonPath("$.maxAttachmentsPerTask", is(10)));

        List<AuditLog> logs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("TaskAttachment", attId);
        assertEquals(1, logs.size());
        assertEquals(AuditAction.CREATE, logs.get(0).getAction());

        mockMvc.perform(delete("/api/tasks/" + taskA1Id + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskA1Id + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/tasks/" + taskA1Id)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        assertEquals(0, taskAttachmentRepository.count());
    }

    @Test
    void perTask10FileQuota_andPerProject50MbQuota_shouldBeEnforcedAndIsolated() throws Exception {
        Long lastId = null;
        for (int i = 1; i <= 10; i++) {
            MvcResult res = mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                            .header("Authorization", "Bearer " + aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                    "file-" + i + ".txt", 1024L, "text/plain", "chk-" + i))))
                    .andExpect(status().isCreated())
                    .andReturn();
            lastId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
        }

        mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "file-11.txt", 1024L, "text/plain", "chk-11"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(delete("/api/tasks/" + taskA1Id + "/attachments/" + lastId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "replacement.txt", 1024L, "text/plain", "chk-repl"))))
                .andExpect(status().isCreated());

        long remaining = TaskAttachmentService.MAX_PROJECT_STORAGE_BYTES - (10L * 1024L);
        mockMvc.perform(post("/api/tasks/" + taskA2Id + "/attachments")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "too-large.bin", remaining + 1L, "application/octet-stream", "chk-big"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        MvcResult fillResult = mockMvc.perform(post("/api/tasks/" + taskA2Id + "/attachments")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "exact-fit.bin", remaining, "application/octet-stream", "chk-fit"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long fillId = objectMapper.readTree(fillResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/tasks/" + taskB1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "proj-b-file.bin", 10L * 1024L * 1024L, "application/octet-stream", "chk-b1"))))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/tasks/" + taskA2Id + "/attachments/" + fillId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/tasks/" + taskA2Id + "/attachments")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "after-free.bin", 2048L, "application/octet-stream", "chk-free"))))
                .andExpect(status().isCreated());
    }

    @Test
    void attachmentEndpoints_authorizationValidationAndNotFound_shouldReturnExpectedStatuses() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "spec.md", 512L, "text/markdown", "sha256:spec"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long attId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskA1Id + "/attachments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/storage-summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(delete("/api/tasks/" + taskA1Id + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "", 512L, "text/plain", "chk"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskA1Id + "/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "zero.txt", 0L, "text/plain", "chk"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/99999/attachments")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskAttachmentRequest(
                                "missing.txt", 100L, "text/plain", "chk"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks/" + taskA2Id + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/99999/storage-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
