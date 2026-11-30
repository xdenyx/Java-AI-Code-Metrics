package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateTaskStatusRequest;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import com.research.tasktracker.service.RateLimiterService;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import org.springframework.transaction.support.TransactionTemplate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AnalyticsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorkLogRepository workLogRepository;

    @Autowired
    private TaskCommentRepository taskCommentRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private RateLimiterService rateLimiterService;

    private String adminToken;
    private String aliceToken;
    private Long projectId;
    private Long otherProjectId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        cleanUpDatabase();

        User admin = new User("Admin", "analytics-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("analytics-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        aliceToken = registerAndGetToken("Alice", "alice@team.com", "alice123");
        registerAndGetToken("Bob", "bob@team.com", "bob123");

        projectId = createProject("Analytics Alpha");
        otherProjectId = createProject("Analytics Beta");
    }

    private void cleanUpDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            workLogRepository.deleteAll();
            taskCommentRepository.deleteAll();
            notificationRepository.deleteAll();
            auditLogRepository.deleteAll();
            List<Task> allTasks = taskRepository.findAll();
            for (Task task : allTasks) {
                task.setSprint(null);
                task.setParentTask(null);
                task.getBlockedBy().clear();
                task.getLabels().clear();
            }
            taskRepository.saveAll(allTasks);
            taskRepository.flush();
            sprintRepository.deleteAll();
            projectRepository.deleteAll();
            userRepository.deleteAll();
        });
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
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Metrics project"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createSprint(Long targetProjectId, String name, LocalDate start, LocalDate end) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + targetProjectId + "/sprints")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(name, "Goal", start, end))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long targetProjectId, TaskRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + targetProjectId + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void velocityBurndownLeadTimeAndWorkload_shouldWorkEndToEnd() throws Exception {
        Long sprint1Id = createSprint(projectId, "Sprint 1", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 4));
        mockMvc.perform(patch("/api/sprints/" + sprint1Id + "/start")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        TaskRequest s1t1 = new TaskRequest("S1 Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.of(2026, 7, 3), "alice@team.com", 6.0, null, null, sprint1Id);
        Long s1t1Id = createTask(projectId, s1t1);
        TaskRequest s1t2 = new TaskRequest("S1 Task 2", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 7, 4), "bob@team.com", 4.0, null, null, sprint1Id);
        Long s1t2Id = createTask(projectId, s1t2);

        mockMvc.perform(post("/api/tasks/" + s1t1Id + "/work-logs")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(5.0, LocalDate.now(), "Dev work"))))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/tasks/" + s1t1Id + "/status")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/tasks/" + s1t2Id + "/status")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/sprints/" + sprint1Id + "/complete")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        Long sprint2Id = createSprint(projectId, "Sprint 2", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4));
        mockMvc.perform(patch("/api/sprints/" + sprint2Id + "/start")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        // Seed tasks in Sprint 2 with deterministic timestamps for burndown and lead time verification
        transactionTemplate.executeWithoutResult(status -> {
            Project proj = projectRepository.findById(projectId).orElseThrow();
            Sprint sp2 = sprintRepository.findById(sprint2Id).orElseThrow();

            Task a = new Task(proj, "Burndown Done Day2", "Desc", TaskStatus.DONE, TaskPriority.URGENT, LocalDate.of(2026, 8, 3), "alice@team.com");
            a.setSprint(sp2);
            a.setEstimatedHours(8.0);
            a.setCreatedAt(LocalDateTime.of(2026, 8, 1, 9, 0));
            a.setStartedAt(LocalDateTime.of(2026, 8, 1, 13, 0));
            a.setResolvedAt(LocalDateTime.of(2026, 8, 2, 9, 0)); // 24h lead, 20h cycle
            taskRepository.save(a);

            Task b = new Task(proj, "Burndown Open", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, LocalDate.of(2026, 8, 2), "bob@team.com");
            b.setSprint(sp2);
            b.setEstimatedHours(4.0);
            b.setCreatedAt(LocalDateTime.of(2026, 8, 1, 9, 0));
            b.setStartedAt(LocalDateTime.of(2026, 8, 2, 9, 0));
            taskRepository.save(b);

            Task c = new Task(proj, "Unassigned Backlog", "Desc", TaskStatus.BACKLOG, TaskPriority.LOW, null, null);
            c.setEstimatedHours(3.0);
            c.setCreatedAt(LocalDateTime.of(2026, 8, 1, 9, 0));
            taskRepository.save(c);
        });

        // 1. Project Velocity (completed sprints only vs includeActive=true)
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/velocity")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.completedSprintCount", is(1)))
                .andExpect(jsonPath("$.totalCompletedTasks", is(2)))
                .andExpect(jsonPath("$.totalCompletedEstimatedHours", is(10.0)))
                .andExpect(jsonPath("$.averageTasksPerSprint", is(2.0)))
                .andExpect(jsonPath("$.averageEstimatedHoursPerSprint", is(10.0)))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].totalLoggedHours", is(5.0)));

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/velocity")
                        .param("includeActive", "true")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedSprintCount", is(1)))
                .andExpect(jsonPath("$.sprints", hasSize(2)))
                .andExpect(jsonPath("$.sprints[1].status", is("ACTIVE")))
                .andExpect(jsonPath("$.sprints[1].completedTasks", is(1)));

        // 2. Sprint Burndown as of 2026-08-03 (Sprint 2 is 2026-08-01..2026-08-04)
        mockMvc.perform(get("/api/sprints/" + sprint2Id + "/burndown")
                        .param("referenceDate", "2026-08-03")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint2Id.intValue())))
                .andExpect(jsonPath("$.totalTasks", is(2)))
                .andExpect(jsonPath("$.completedTasks", is(1)))
                .andExpect(jsonPath("$.remainingTasks", is(1)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(12.0)))
                .andExpect(jsonPath("$.completedEstimatedHours", is(8.0)))
                .andExpect(jsonPath("$.remainingEstimatedHours", is(4.0)))
                .andExpect(jsonPath("$.dataPoints", hasSize(4)))
                .andExpect(jsonPath("$.dataPoints[0].idealRemainingHours", is(12.0)))
                .andExpect(jsonPath("$.dataPoints[0].actualRemainingHours", is(12.0)))
                .andExpect(jsonPath("$.dataPoints[1].idealRemainingHours", is(8.0)))
                .andExpect(jsonPath("$.dataPoints[1].actualRemainingHours", is(4.0)))
                .andExpect(jsonPath("$.dataPoints[1].completedTasksOnDate", is(1)))
                .andExpect(jsonPath("$.dataPoints[1].completedHoursOnDate", is(8.0)))
                .andExpect(jsonPath("$.dataPoints[2].actualRemainingTasks", is(1)))
                .andExpect(jsonPath("$.dataPoints[3].idealRemainingHours", is(0.0)))
                .andExpect(jsonPath("$.dataPoints[3].actualRemainingTasks", nullValue()));

        // 3. Lead Time Analytics (scoped to Sprint 2 and full project)
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/lead-time")
                        .param("sprintId", sprint2Id.toString())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks", is(2)))
                .andExpect(jsonPath("$.completedTaskCount", is(1)))
                .andExpect(jsonPath("$.averageLeadTimeHours", is(24.0)))
                .andExpect(jsonPath("$.averageLeadTimeDays", is(1.0)))
                .andExpect(jsonPath("$.minLeadTimeHours", is(24.0)))
                .andExpect(jsonPath("$.maxLeadTimeHours", is(24.0)))
                .andExpect(jsonPath("$.averageCycleTimeHours", is(20.0)));

        // 4. Workload Distribution (full project as of 2026-08-05 so Bob's 2026-08-02 task is overdue)
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/workload")
                        .param("referenceDate", "2026-08-05")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks", is(5)))
                .andExpect(jsonPath("$.assignedTaskCount", is(4)))
                .andExpect(jsonPath("$.unassignedTaskCount", is(1)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(25.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(5.0)))
                .andExpect(jsonPath("$.unassignedEstimatedHours", is(3.0)))
                .andExpect(jsonPath("$.assignees", hasSize(2)))
                .andExpect(jsonPath("$.assignees[0].assigneeEmail", is("alice@team.com")))
                .andExpect(jsonPath("$.assignees[0].assigneeName", is("Alice")))
                .andExpect(jsonPath("$.assignees[0].totalTasks", is(2)))
                .andExpect(jsonPath("$.assignees[0].doneCount", is(2)))
                .andExpect(jsonPath("$.assignees[0].overdueCount", is(0)))
                .andExpect(jsonPath("$.assignees[0].totalEstimatedHours", is(14.0)))
                .andExpect(jsonPath("$.assignees[0].totalLoggedHours", is(5.0)))
                .andExpect(jsonPath("$.assignees[0].workloadSharePercentage", is(40.0)))
                .andExpect(jsonPath("$.assignees[1].assigneeEmail", is("bob@team.com")))
                .andExpect(jsonPath("$.assignees[1].totalTasks", is(2)))
                .andExpect(jsonPath("$.assignees[1].overdueCount", is(1)));

        // 5. Combined Project Analytics Summary
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.velocity", notNullValue()))
                .andExpect(jsonPath("$.leadTime", notNullValue()))
                .andExpect(jsonPath("$.workload", notNullValue()));
    }

    @Test
    void analyticsEndpoints_authValidationAndNotFound_shouldReturnExpectedStatuses() throws Exception {
        Long otherSprintId = createSprint(otherProjectId, "Beta Sprint", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 7));

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/velocity"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sprints/" + otherSprintId + "/burndown"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/projects/99999/analytics/velocity")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/sprints/99999/burndown")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/99999/analytics/lead-time")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/projects/99999/analytics/workload")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/lead-time")
                        .param("sprintId", otherSprintId.toString())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/workload")
                        .param("sprintId", otherSprintId.toString())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/sprints/" + otherSprintId + "/burndown")
                        .param("referenceDate", "not-a-date")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/lead-time")
                        .param("priority", "INVALID_PRIORITY")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }
}