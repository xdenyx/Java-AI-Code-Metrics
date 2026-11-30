package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectSnapshotResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.ConflictResolutionStrategy;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import com.research.tasktracker.service.RateLimiterService;
import java.time.LocalDate;
import java.util.Collections;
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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PortfolioAndExportImportIntegrationTest {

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
    private TaskRepository taskRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private String adminToken;
    private String memberToken;
    private Long projectAlphaId;
    private Long projectBetaId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        cleanUpDatabase();

        User admin = new User("Admin", "port-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("port-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Alice", "alice@team.com", "alice123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberReg.getResponse().getContentAsString()).get("token").asText();

        projectAlphaId = createProject("Portfolio Alpha", "owner@team.com");
        projectBetaId = createProject("Portfolio Beta", "owner@team.com");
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
            labelRepository.deleteAll();
            projectRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    private Long createProject(String name, String ownerEmail) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Desc", ownerEmail))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void crossProjectPortfolioReport_shouldAggregateMetricsAndFilterCorrectly() throws Exception {
        Long s1Id = createSprint(projectAlphaId, "Alpha Sprint 1", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 14));
        mockMvc.perform(patch("/api/sprints/" + s1Id + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        createLabel(projectAlphaId, "Backend", "#0000FF");

        TaskRequest a1 = new TaskRequest("Alpha Done", "Desc", TaskStatus.DONE, TaskPriority.HIGH, LocalDate.of(2026, 9, 5), "alice@team.com", 6.0, null, null, s1Id);
        Long a1Id = createTask(projectAlphaId, a1);
        TaskRequest a2 = new TaskRequest("Alpha Overdue", "Desc", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.of(2026, 9, 3), "alice@team.com", 4.0, null, null, s1Id);
        createTask(projectAlphaId, a2);

        TaskRequest b1 = new TaskRequest("Beta Open", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, LocalDate.of(2026, 9, 20), null, 5.0, null, null, null);
        createTask(projectBetaId, b1);

        mockMvc.perform(post("/api/tasks/" + a1Id + "/work-logs")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WorkLogRequest(3.5, LocalDate.now(), "Work"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/portfolio/report")
                        .param("referenceDate", "2026-09-10")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects", is(2)))
                .andExpect(jsonPath("$.activeProjects", is(2)))
                .andExpect(jsonPath("$.totalTasks", is(3)))
                .andExpect(jsonPath("$.completedTasks", is(1)))
                .andExpect(jsonPath("$.activeTasks", is(2)))
                .andExpect(jsonPath("$.overdueTasks", is(1)))
                .andExpect(jsonPath("$.overallCompletionRatePercentage", is(33.33)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(15.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(3.5)))
                .andExpect(jsonPath("$.projects", hasSize(2)))
                .andExpect(jsonPath("$.projects[0].projectName", is("Portfolio Alpha")))
                .andExpect(jsonPath("$.projects[0].activeSprints", is(1)))
                .andExpect(jsonPath("$.projects[0].totalLabels", is(1)));

        mockMvc.perform(get("/api/portfolio/report")
                        .param("projectIds", projectAlphaId.toString())
                        .param("referenceDate", "2026-09-10")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects", is(1)))
                .andExpect(jsonPath("$.totalTasks", is(2)));
    }

    @Test
    void exportAndImportProject_withSkipOverwriteAndDuplicateStrategies_shouldWorkEndToEnd() throws Exception {
        Long bugId = createLabel(projectAlphaId, "Bug", "#FF0000");
        Long sprintId = createSprint(projectAlphaId, "Release Sprint", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 14));

        TaskRequest parentReq = new TaskRequest(
                "Parent Task", "Root work", TaskStatus.IN_PROGRESS, TaskPriority.HIGH,
                LocalDate.of(2026, 10, 10), "alice@team.com", 8.0, null, null, sprintId,
                Collections.singletonList(bugId), null,
                Collections.singletonList(new TaskChecklistItemDto("Design", true)));
        Long parentId = createTask(projectAlphaId, parentReq);

        TaskRequest childReq = new TaskRequest(
                "Child Task", "Sub work", TaskStatus.TODO, TaskPriority.MEDIUM,
                null, null, 2.0, parentId, Collections.singletonList(parentId), sprintId, null);
        createTask(projectAlphaId, childReq);

        mockMvc.perform(post("/api/tasks/" + parentId + "/comments")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskCommentRequest("Snapshot comment"))))
                .andExpect(status().isCreated());

        // 1. Export Project Alpha
        MvcResult exportRes = mockMvc.perform(get("/api/projects/" + projectAlphaId + "/export")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotVersion", is("1.0")))
                .andExpect(jsonPath("$.project.name", is("Portfolio Alpha")))
                .andExpect(jsonPath("$.labels", hasSize(1)))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.tasks", hasSize(2)))
                .andExpect(jsonPath("$.tasks[0].comments", hasSize(1)))
                .andExpect(jsonPath("$.tasks[1].parentTaskOriginalId", is(parentId.intValue())))
                .andExpect(jsonPath("$.tasks[1].blockerTaskOriginalIds", contains(parentId.intValue())))
                .andReturn();
        ProjectSnapshotResponse snapshot = objectMapper.readValue(
                exportRes.getResponse().getContentAsString(), ProjectSnapshotResponse.class);

        // 2. Import with SKIP (conflict on 'Portfolio Alpha')
        mockMvc.perform(post("/api/projects/import")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectImportRequest(snapshot, ConflictResolutionStrategy.SKIP))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome", is("SKIPPED")))
                .andExpect(jsonPath("$.conflictDetected", is(true)))
                .andExpect(jsonPath("$.projectId", is(projectAlphaId.intValue())))
                .andExpect(jsonPath("$.importedTaskCount", is(0)));

        // 3. Import with DUPLICATE -> creates 'Portfolio Alpha (Copy)'
        MvcResult dupRes = mockMvc.perform(post("/api/projects/import")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectImportRequest(snapshot, ConflictResolutionStrategy.DUPLICATE))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome", is("DUPLICATED")))
                .andExpect(jsonPath("$.conflictDetected", is(true)))
                .andExpect(jsonPath("$.projectName", is("Portfolio Alpha (Copy)")))
                .andExpect(jsonPath("$.importedLabelCount", is(1)))
                .andExpect(jsonPath("$.importedSprintCount", is(1)))
                .andExpect(jsonPath("$.importedTaskCount", is(2)))
                .andExpect(jsonPath("$.importedCommentCount", is(1)))
                .andReturn();
        Long duplicatedId = objectMapper.readTree(dupRes.getResponse().getContentAsString()).get("projectId").asLong();
        assertNotEquals(projectAlphaId, duplicatedId);

        // Verify duplicated project has its own exported snapshot with intact hierarchy & comments
        mockMvc.perform(get("/api/projects/" + duplicatedId + "/export")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.name", is("Portfolio Alpha (Copy)")))
                .andExpect(jsonPath("$.tasks", hasSize(2)))
                .andExpect(jsonPath("$.tasks[0].comments[0].content", is("Snapshot comment")))
                .andExpect(jsonPath("$.tasks[1].parentTaskOriginalId", notNullValue()));

        // 4. Modify snapshot description and OVERWRITE existing 'Portfolio Alpha'
        snapshot.getProject().setDescription("Overwritten Description");
        mockMvc.perform(post("/api/projects/import")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectImportRequest(snapshot, ConflictResolutionStrategy.OVERWRITE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome", is("OVERWRITTEN")))
                .andExpect(jsonPath("$.projectId", is(projectAlphaId.intValue())))
                .andExpect(jsonPath("$.importedTaskCount", is(2)));

        mockMvc.perform(get("/api/projects/" + projectAlphaId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description", is("Overwritten Description")));
        assertEquals(2, taskRepository.findByProjectId(projectAlphaId).size());
    }

    @Test
    void portfolioAndExportImportEndpoints_authValidationAndNotFound_shouldReturnExpectedStatuses() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectAlphaId + "/export"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/projects/import")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(get("/api/projects/99999/export")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/portfolio/report")
                        .param("projectIds", "99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(post("/api/projects/import")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    private Long createLabel(Long projectId, String name, String color) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest(name, color))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createSprint(Long projectId, String name, LocalDate start, LocalDate end) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(name, "Goal", start, end))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long projectId, TaskRequest req) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
