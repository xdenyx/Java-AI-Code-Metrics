package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateTaskEstimateRequest;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import com.research.tasktracker.service.RateLimiterService;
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
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WorkLogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private WorkLogRepository workLogRepository;

    @Autowired
    private TaskCommentRepository taskCommentRepository;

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
    private Long taskId;
    private Long secondTaskId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        workLogRepository.deleteAll();
        taskCommentRepository.deleteAll();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "wl-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("wl-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        bobToken = registerAndGetToken("Bob", "bob@team.com", "bob123");

        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Time Project", "Work log integration"))))
                .andExpect(status().isCreated())
                .andReturn();
        projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

        TaskRequest t1Req = new TaskRequest("Build Time Tracking", "Feature", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(5), "alice@team.com");
        t1Req.setEstimatedHours(10.0);
        taskId = createTask(projectId, t1Req, aliceToken);

        TaskRequest t2Req = new TaskRequest("Write Documentation", "Docs", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(7), "bob@team.com");
        t2Req.setEstimatedHours(4.0);
        secondTaskId = createTask(projectId, t2Req, bobToken);
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Long createTask(Long targetProjectId, TaskRequest request, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + targetProjectId + "/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void logWorkAndCalculateTaskAndProjectTimeSummaries_shouldWorkEndToEnd() throws Exception {
        LocalDate today = LocalDate.now();

        MvcResult wl1Result = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(3.5, today.minusDays(1), "Designed schema"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.authorEmail", is("alice@team.com")))
                .andExpect(jsonPath("$.authorName", is("Alice")))
                .andExpect(jsonPath("$.spentHours", is(3.5)))
                .andExpect(jsonPath("$.workDate", is(today.minusDays(1).toString())))
                .andExpect(jsonPath("$.description", is("Designed schema")))
                .andReturn();
        Long wl1Id = objectMapper.readTree(wl1Result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(2.5, today, "Implemented service"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/tasks/" + secondTaskId + "/work-logs")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(5.5, today, "Drafted user guide"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours", is(10.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(6.0)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].spentHours", is(2.5)))
                .andExpect(jsonPath("$[1].spentHours", is(3.5)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs")
                        .param("from", today.toString())
                        .param("to", today.toString())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].authorEmail", is("bob@team.com")));

        mockMvc.perform(get("/api/tasks/" + taskId + "/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.estimatedHours", is(10.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(6.0)))
                .andExpect(jsonPath("$.remainingHours", is(4.0)))
                .andExpect(jsonPath("$.varianceHours", is(-4.0)))
                .andExpect(jsonPath("$.overEstimate", is(false)))
                .andExpect(jsonPath("$.workLogCount", is(2)));

        mockMvc.perform(get("/api/tasks/" + secondTaskId + "/time-summary")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours", is(4.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(5.5)))
                .andExpect(jsonPath("$.remainingHours", is(0.0)))
                .andExpect(jsonPath("$.varianceHours", is(1.5)))
                .andExpect(jsonPath("$.overEstimate", is(true)))
                .andExpect(jsonPath("$.workLogCount", is(1)));

        mockMvc.perform(get("/api/projects/" + projectId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(get("/api/projects/" + projectId + "/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.totalTasks", is(2)))
                .andExpect(jsonPath("$.tasksWithEstimate", is(2)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(14.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(11.5)))
                .andExpect(jsonPath("$.remainingHours", is(2.5)))
                .andExpect(jsonPath("$.varianceHours", is(-2.5)))
                .andExpect(jsonPath("$.overEstimate", is(false)))
                .andExpect(jsonPath("$.totalWorkLogCount", is(3)))
                .andExpect(jsonPath("$.taskSummaries", hasSize(2)));

        List<AuditLog> wlLogs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("WorkLog", wl1Id);
        assertEquals(1, wlLogs.size());
        assertEquals(AuditAction.CREATE, wlLogs.get(0).getAction());
    }

    @Test
    void updateEstimateUpdateWorkLogDeleteAndCascade_shouldReflectInSummaries() throws Exception {
        LocalDate today = LocalDate.now();
        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(4.0, today, "Initial log"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long workLogId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/tasks/" + taskId + "/estimate")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskEstimateRequest(3.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours", is(3.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(4.0)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overEstimate", is(true)))
                .andExpect(jsonPath("$.varianceHours", is(1.0)));

        mockMvc.perform(put("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, today, "Adjusted log"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spentHours", is(2.0)))
                .andExpect(jsonPath("$.description", is("Adjusted log")));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(1.5, today, "Patched log"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spentHours", is(1.5)));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/estimate")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskEstimateRequest(null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours", nullValue()));

        mockMvc.perform(get("/api/tasks/" + taskId + "/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours", nullValue()))
                .andExpect(jsonPath("$.totalLoggedHours", is(1.5)))
                .andExpect(jsonPath("$.overEstimate", is(false)));

        mockMvc.perform(delete("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(1.0, today, "Before cascade"))))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        assertEquals(0, workLogRepository.count());
    }

    @Test
    void workLogAndEstimateEndpoints_validationAuthAndNotFound_shouldReturnExpectedErrors() throws Exception {
        LocalDate today = LocalDate.now();
        MvcResult createResult = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, today, "Alice work"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long workLogId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectId + "/time-summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(put("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(3.0, today, "Bob edit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(delete("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(0.0, today, "Zero"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, today.plusDays(1), "Future"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, today, "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/estimate")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskEstimateRequest(-5.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs")
                        .param("from", today.toString())
                        .param("to", today.minusDays(2).toString())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks/99999/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/99999/time-summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks/" + secondTaskId + "/work-logs/" + workLogId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
