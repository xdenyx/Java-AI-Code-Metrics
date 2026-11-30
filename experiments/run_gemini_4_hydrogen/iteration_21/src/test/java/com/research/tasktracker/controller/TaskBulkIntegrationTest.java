package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.BulkTaskAssignRequest;
import com.research.tasktracker.dto.BulkTaskLabelRequest;
import com.research.tasktracker.dto.BulkTaskStatusUpdateRequest;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.BulkLabelAction;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskStatusHistoryRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.SimulatedEmailService;
import java.util.Arrays;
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
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TaskBulkIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private SimulatedEmailService simulatedEmailService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TaskStatusHistoryRepository taskStatusHistoryRepository;

    @Autowired
    private TaskRepository taskRepository;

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
    private Long projectAId;
    private Long projectBId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        cleanUpDatabase();

        User admin = new User("Admin", "bulk-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("bulk-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Alice", "alice@team.com", "alice123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Bob", "bob@team.com", "bob123"))))
                .andExpect(status().isCreated());

        projectAId = createProject("Bulk Alpha");
        projectBId = createProject("Bulk Beta");
    }

    private void cleanUpDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            simulatedEmailService.clear();
            notificationRepository.deleteAll();
            auditLogRepository.deleteAll();
            taskStatusHistoryRepository.deleteAll();
            List<Task> allTasks = taskRepository.findAll();
            for (Task task : allTasks) {
                task.setSprint(null);
                task.setParentTask(null);
                task.getBlockedBy().clear();
                task.getLabels().clear();
            }
            taskRepository.saveAll(allTasks);
            taskRepository.flush();
            labelRepository.deleteAll();
            projectRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    private Long createProject(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Bulk test project"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long projectId, String title, TaskStatus status, List<Long> blockerIds) throws Exception {
        TaskRequest req = new TaskRequest(title, "Desc", status, TaskPriority.MEDIUM, null, null, null, blockerIds);
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createLabel(Long projectId, String name, String color) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest(name, color))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void bulkStatusUpdate_transactionalMode_shouldCommitAllOrRollbackAtomically() throws Exception {
        Long todoTaskId = createTask(projectAId, "Todo Task", TaskStatus.TODO, null);
        Long inProgressTaskId = createTask(projectAId, "WIP Task", TaskStatus.IN_PROGRESS, null);
        Long backlogTaskId = createTask(projectAId, "Backlog Task", TaskStatus.BACKLOG, null);
        Long doneTaskId = createTask(projectAId, "Done Task", TaskStatus.DONE, null);

        long initialHistoryCount = taskStatusHistoryRepository.count();
        long initialAuditCount = auditLogRepository.count();

        // 1. Transactional failure: BACKLOG -> DONE is disallowed, so TODO and IN_PROGRESS must roll back too
        BulkTaskStatusUpdateRequest failingTxReq = new BulkTaskStatusUpdateRequest(
                Arrays.asList(todoTaskId, backlogTaskId, inProgressTaskId),
                TaskStatus.DONE,
                null,
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failingTxReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.operationType", is("STATUS_UPDATE")))
                .andExpect(jsonPath("$.mode", is("TRANSACTIONAL")))
                .andExpect(jsonPath("$.rolledBack", is(true)))
                .andExpect(jsonPath("$.totalRequested", is(3)))
                .andExpect(jsonPath("$.succeededCount", is(0)))
                .andExpect(jsonPath("$.failedCount", is(1)))
                .andExpect(jsonPath("$.rolledBackCount", is(2)))
                .andExpect(jsonPath("$.results[0].itemStatus", is("ROLLED_BACK")))
                .andExpect(jsonPath("$.results[0].task", nullValue()))
                .andExpect(jsonPath("$.results[1].itemStatus", is("FAILED")))
                .andExpect(jsonPath("$.results[1].httpStatus", is(400)))
                .andExpect(jsonPath("$.results[1].errorType", is("InvalidWorkflowTransitionException")))
                .andExpect(jsonPath("$.results[2].itemStatus", is("ROLLED_BACK")));

        assertEquals(TaskStatus.TODO, taskRepository.findById(todoTaskId).orElseThrow().getStatus());
        assertEquals(TaskStatus.BACKLOG, taskRepository.findById(backlogTaskId).orElseThrow().getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(inProgressTaskId).orElseThrow().getStatus());
        assertEquals(initialHistoryCount, taskStatusHistoryRepository.count());
        assertEquals(initialAuditCount, auditLogRepository.count());

        // 2. Transactional role restriction: MEMBER trying DONE -> TODO returns 403 and rolls back
        BulkTaskStatusUpdateRequest forbiddenTxReq = new BulkTaskStatusUpdateRequest(
                Collections.singletonList(doneTaskId),
                TaskStatus.TODO,
                null,
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(post("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forbiddenTxReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.rolledBack", is(true)))
                .andExpect(jsonPath("$.results[0].httpStatus", is(403)));

        assertEquals(TaskStatus.DONE, taskRepository.findById(doneTaskId).orElseThrow().getStatus());

        // 3. Transactional success: move TODO and IN_PROGRESS to BLOCKED with resolution comment
        BulkTaskStatusUpdateRequest validTxReq = new BulkTaskStatusUpdateRequest(
                Arrays.asList(todoTaskId, inProgressTaskId),
                TaskStatus.BLOCKED,
                "Waiting for vendor API",
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validTxReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rolledBack", is(false)))
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.failedCount", is(0)))
                .andExpect(jsonPath("$.results[0].task.status", is("BLOCKED")))
                .andExpect(jsonPath("$.results[0].task.resolutionComment", is("Waiting for vendor API")))
                .andExpect(jsonPath("$.results[1].task.status", is("BLOCKED")));

        assertEquals(TaskStatus.BLOCKED, taskRepository.findById(todoTaskId).orElseThrow().getStatus());
        assertEquals(TaskStatus.BLOCKED, taskRepository.findById(inProgressTaskId).orElseThrow().getStatus());
        assertEquals(initialHistoryCount + 2, taskStatusHistoryRepository.count());
    }

    @Test
    void bulkStatusUpdate_bestEffortMode_shouldPersistValidAndReportPerItemFailures() throws Exception {
        Long t1 = createTask(projectAId, "Task 1", TaskStatus.TODO, null);
        Long blocker = createTask(projectAId, "Blocker", TaskStatus.TODO, null);
        Long blocked = createTask(projectAId, "Blocked", TaskStatus.IN_PROGRESS, Collections.singletonList(blocker));
        Long t3 = createTask(projectAId, "Task 3", TaskStatus.IN_PROGRESS, null);

        BulkTaskStatusUpdateRequest req = new BulkTaskStatusUpdateRequest(
                Arrays.asList(t1, blocked, 99999L, t3),
                TaskStatus.DONE,
                "Shipped",
                BulkExecutionMode.BEST_EFFORT
        );
        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode", is("BEST_EFFORT")))
                .andExpect(jsonPath("$.rolledBack", is(false)))
                .andExpect(jsonPath("$.totalRequested", is(4)))
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.failedCount", is(2)))
                .andExpect(jsonPath("$.rolledBackCount", is(0)))
                .andExpect(jsonPath("$.results[0].success", is(true)))
                .andExpect(jsonPath("$.results[0].task.status", is("DONE")))
                .andExpect(jsonPath("$.results[1].success", is(false)))
                .andExpect(jsonPath("$.results[1].httpStatus", is(400)))
                .andExpect(jsonPath("$.results[1].errorType", is("TaskBlockedException")))
                .andExpect(jsonPath("$.results[2].success", is(false)))
                .andExpect(jsonPath("$.results[2].httpStatus", is(404)))
                .andExpect(jsonPath("$.results[2].errorType", is("ResourceNotFoundException")))
                .andExpect(jsonPath("$.results[3].success", is(true)))
                .andExpect(jsonPath("$.results[3].task.status", is("DONE")));

        assertEquals(TaskStatus.DONE, taskRepository.findById(t1).orElseThrow().getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(blocked).orElseThrow().getStatus());
        assertEquals(TaskStatus.DONE, taskRepository.findById(t3).orElseThrow().getStatus());
    }

    @Test
    void bulkReassignment_transactionalRollbackAndBestEffortPartialFailure_shouldHandleEventsCorrectly() throws Exception {
        Long t1 = createTask(projectAId, "Active 1", TaskStatus.TODO, null);
        Long archived = createTask(projectAId, "Archived", TaskStatus.ARCHIVED, null);
        Long t2 = createTask(projectAId, "Active 2", TaskStatus.IN_PROGRESS, null);

        // 1. Transactional mode fails on archived task -> t1 must roll back and ZERO emails/notifications sent
        BulkTaskAssignRequest txFailReq = new BulkTaskAssignRequest(
                Arrays.asList(t1, archived),
                "bob@team.com",
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/assign")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(txFailReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.operationType", is("REASSIGNMENT")))
                .andExpect(jsonPath("$.rolledBack", is(true)))
                .andExpect(jsonPath("$.succeededCount", is(0)))
                .andExpect(jsonPath("$.failedCount", is(1)))
                .andExpect(jsonPath("$.rolledBackCount", is(1)));

        assertNull(taskRepository.findById(t1).orElseThrow().getAssigneeEmail());
        assertEquals(0, simulatedEmailService.getSentEmails().size());
        assertEquals(0, notificationRepository.count());

        // 2. Best-effort mode commits t1 and t2 while reporting failures on archived and 99999
        BulkTaskAssignRequest bestEffortReq = new BulkTaskAssignRequest(
                Arrays.asList(t1, archived, 99999L, t2),
                "bob@team.com",
                BulkExecutionMode.BEST_EFFORT
        );
        mockMvc.perform(post("/api/tasks/bulk/assign")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bestEffortReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rolledBack", is(false)))
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.failedCount", is(2)))
                .andExpect(jsonPath("$.results[0].task.assigneeEmail", is("bob@team.com")))
                .andExpect(jsonPath("$.results[1].httpStatus", is(400)))
                .andExpect(jsonPath("$.results[2].httpStatus", is(404)))
                .andExpect(jsonPath("$.results[3].task.assigneeEmail", is("bob@team.com")));

        assertEquals("bob@team.com", taskRepository.findById(t1).orElseThrow().getAssigneeEmail());
        assertNull(taskRepository.findById(archived).orElseThrow().getAssigneeEmail());
        assertEquals("bob@team.com", taskRepository.findById(t2).orElseThrow().getAssigneeEmail());
        assertEquals(2, simulatedEmailService.getSentEmailsForRecipient("bob@team.com").size());
        assertEquals(2, notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("bob@team.com").size());

        List<AuditLog> t1Logs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("Task", t1);
        assertTrue(t1Logs.stream().anyMatch(l -> l.getAction() == AuditAction.UPDATE && l.getDetails().contains("bob@team.com")));
    }

    @Test
    void bulkLabelApplication_addReplaceRemoveWithCrossProjectPartialFailure_shouldWorkEndToEnd() throws Exception {
        Long bugLabelId = createLabel(projectAId, "Bug", "#FF0000");
        Long backendLabelId = createLabel(projectAId, "Backend", "#0000FF");
        Long taskA1 = createTask(projectAId, "Alpha 1", TaskStatus.TODO, null);
        Long taskA2 = createTask(projectAId, "Alpha 2", TaskStatus.TODO, null);
        Long taskB1 = createTask(projectBId, "Beta 1", TaskStatus.TODO, null);

        // Pre-apply Bug label to taskA1 to verify idempotent ADD
        mockMvc.perform(post("/api/tasks/" + taskA1 + "/labels/" + bugLabelId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        // 1. Transactional mode with cross-project taskB1 -> rolls back taskA2 label change
        BulkTaskLabelRequest txCrossProject = new BulkTaskLabelRequest(
                Arrays.asList(taskA2, taskB1),
                Collections.singletonList(bugLabelId),
                BulkLabelAction.ADD,
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(txCrossProject)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.operationType", is("LABEL_APPLICATION")))
                .andExpect(jsonPath("$.rolledBack", is(true)))
                .andExpect(jsonPath("$.rolledBackCount", is(1)))
                .andExpect(jsonPath("$.failedCount", is(1)));

        mockMvc.perform(get("/api/tasks/" + taskA2 + "/labels")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 2. Best-effort ADD [Bug, Backend] across taskA1 (already has Bug), taskB1 (cross-project), taskA2 (valid)
        BulkTaskLabelRequest bestEffortAdd = new BulkTaskLabelRequest(
                Arrays.asList(taskA1, taskB1, taskA2),
                Arrays.asList(bugLabelId, backendLabelId),
                BulkLabelAction.ADD,
                BulkExecutionMode.BEST_EFFORT
        );
        mockMvc.perform(post("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bestEffortAdd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rolledBack", is(false)))
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.failedCount", is(1)))
                .andExpect(jsonPath("$.results[0].task.labelIds", contains(backendLabelId.intValue(), bugLabelId.intValue())))
                .andExpect(jsonPath("$.results[1].httpStatus", is(400)))
                .andExpect(jsonPath("$.results[2].task.labelIds", contains(backendLabelId.intValue(), bugLabelId.intValue())));

        // 3. Transactional REPLACE and REMOVE
        BulkTaskLabelRequest replaceReq = new BulkTaskLabelRequest(
                Arrays.asList(taskA1, taskA2),
                Collections.singletonList(backendLabelId),
                BulkLabelAction.REPLACE,
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replaceReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.results[0].task.labelIds", contains(backendLabelId.intValue())))
                .andExpect(jsonPath("$.results[1].task.labelIds", contains(backendLabelId.intValue())));

        BulkTaskLabelRequest removeReq = new BulkTaskLabelRequest(
                Arrays.asList(taskA1, taskA2),
                Collections.singletonList(backendLabelId),
                BulkLabelAction.REMOVE,
                BulkExecutionMode.TRANSACTIONAL
        );
        mockMvc.perform(patch("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(removeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeededCount", is(2)))
                .andExpect(jsonPath("$.results[0].task.labelIds", hasSize(0)))
                .andExpect(jsonPath("$.results[1].task.labelIds", hasSize(0)));
    }

    @Test
    void bulkEndpoints_authValidationAndMissingLabel_shouldReturnExpectedStatuses() throws Exception {
        Long taskId = createTask(projectAId, "Validation Task", TaskStatus.TODO, null);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskStatusUpdateRequest(
                                Collections.singletonList(taskId), TaskStatus.IN_PROGRESS, null, BulkExecutionMode.TRANSACTIONAL))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskStatusUpdateRequest(
                                Collections.emptyList(), TaskStatus.IN_PROGRESS, null, BulkExecutionMode.TRANSACTIONAL))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskStatusUpdateRequest(
                                Arrays.asList(taskId, taskId), TaskStatus.IN_PROGRESS, null, BulkExecutionMode.TRANSACTIONAL))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskIds\":[1],\"status\":\"IN_PROGRESS\",\"mode\":\"INVALID_MODE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/bulk/assign")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskAssignRequest(
                                Collections.singletonList(taskId), "not-an-email", BulkExecutionMode.BEST_EFFORT))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskLabelRequest(
                                Collections.singletonList(taskId), Collections.singletonList(99999L), BulkLabelAction.ADD, BulkExecutionMode.BEST_EFFORT))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(patch("/api/tasks/bulk/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BulkTaskLabelRequest(
                                Collections.singletonList(taskId), Collections.emptyList(), BulkLabelAction.ADD, BulkExecutionMode.BEST_EFFORT))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }
}
