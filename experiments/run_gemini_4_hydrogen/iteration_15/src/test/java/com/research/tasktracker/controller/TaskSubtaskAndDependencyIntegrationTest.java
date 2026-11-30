package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskDependencyRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateParentTaskRequest;
import com.research.tasktracker.dto.UpdateTaskStatusRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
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
import static org.hamcrest.Matchers.nullValue;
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
class TaskSubtaskAndDependencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private String adminToken;
    private String memberToken;
    private Long projectId;
    private Long secondProjectId;

    @BeforeEach
    void setUp() throws Exception {
        cleanUpDatabase();

        User admin = new User("Admin", "dep-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("dep-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Member", "dep-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        projectId = createProject("Hierarchy Project");
        secondProjectId = createProject("Second Project");
    }

    private void cleanUpDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            List<Task> allTasks = taskRepository.findAll();
            for (Task task : allTasks) {
                task.setParentTask(null);
                task.getBlockedBy().clear();
            }
            taskRepository.saveAll(allTasks);
            taskRepository.flush();
            auditLogRepository.deleteAll();
            projectRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    private Long createProject(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long targetProjectId, TaskRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + targetProjectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void subtaskLifecycle_createRetrieveReparentAndCascadeDelete_shouldWork() throws Exception {
        Long parentId = createTask(projectId, new TaskRequest("Epic Task", "Parent", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(10), null));

        MvcResult sub1Result = mockMvc.perform(post("/api/tasks/" + parentId + "/subtasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Subtask 1", "Step 1", TaskStatus.TODO, TaskPriority.MEDIUM, null, null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.parentTaskId", is(parentId.intValue())))
                .andReturn();
        Long sub1Id = objectMapper.readTree(sub1Result.getResponse().getContentAsString()).get("id").asLong();

        Long sub2Id = createTask(projectId, new TaskRequest("Subtask 2", "Step 2", TaskStatus.IN_PROGRESS, TaskPriority.LOW, null, null, parentId, null));
        Long grandChildId = createTask(projectId, new TaskRequest("Grandchild", "Deep step", TaskStatus.TODO, TaskPriority.LOW, null, null, sub1Id, null));

        mockMvc.perform(get("/api/tasks/" + parentId + "/subtasks")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(sub1Id.intValue())))
                .andExpect(jsonPath("$[1].id", is(sub2Id.intValue())));

        mockMvc.perform(get("/api/tasks/" + parentId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtaskIds", contains(sub1Id.intValue(), sub2Id.intValue())));

        mockMvc.perform(get("/api/tasks")
                        .param("parentTaskId", parentId.toString())
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));

        mockMvc.perform(patch("/api/tasks/" + parentId + "/parent")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateParentTaskRequest(grandChildId))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/" + parentId + "/parent")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateParentTaskRequest(parentId))))
                .andExpect(status().isBadRequest());

        Long otherProjTaskId = createTask(secondProjectId, new TaskRequest("Other Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));
        mockMvc.perform(patch("/api/tasks/" + sub2Id + "/parent")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateParentTaskRequest(otherProjTaskId))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/tasks/" + sub2Id + "/parent")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateParentTaskRequest(null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentTaskId", nullValue()));

        mockMvc.perform(delete("/api/tasks/" + parentId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + sub1Id)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + grandChildId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + sub2Id)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());
    }

    @Test
    void taskDependencies_shouldEnforceDoneRuleAndRejectCircularBlockers() throws Exception {
        Long taskA = createTask(projectId, new TaskRequest("Task A", "Design", TaskStatus.TODO, TaskPriority.HIGH, null, null));
        Long taskB = createTask(projectId, new TaskRequest("Task B", "Implement", TaskStatus.TODO, TaskPriority.HIGH, null, null));
        Long taskC = createTask(projectId, new TaskRequest("Task C", "Deploy", TaskStatus.TODO, TaskPriority.URGENT, null, null));

        mockMvc.perform(post("/api/tasks/" + taskB + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockerTaskIds", contains(taskA.intValue())));

        mockMvc.perform(post("/api/tasks/" + taskC + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockerTaskIds", contains(taskB.intValue())));

        mockMvc.perform(get("/api/tasks/" + taskC + "/blockers")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskB.intValue())));

        mockMvc.perform(get("/api/tasks/" + taskB)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockerTaskIds", contains(taskA.intValue())))
                .andExpect(jsonPath("$.blockingTaskIds", contains(taskC.intValue())));

        mockMvc.perform(post("/api/tasks/" + taskA + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskA))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskA + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskB))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskA + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskC))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskB + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(taskA))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        mockMvc.perform(patch("/api/tasks/" + taskB + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(put("/api/tasks/" + taskB)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Task B", "Implement", TaskStatus.DONE, TaskPriority.HIGH, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/" + taskA + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")));

        mockMvc.perform(patch("/api/tasks/" + taskC + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/tasks/" + taskB + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")));

        mockMvc.perform(patch("/api/tasks/" + taskC + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.DONE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")));

        mockMvc.perform(delete("/api/tasks/" + taskC + "/blockers/" + taskB)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskC + "/blockers")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        List<AuditLog> logs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("Task", taskC);
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.UPDATE && l.getDetails().contains("Added blocker")));
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.UPDATE && l.getDetails().contains("Removed blocker")));
    }

    @Test
    void createTaskDoneWithIncompleteBlockerAndProjectDeletion_shouldWorkCorrectly() throws Exception {
        Long blockerId = createTask(projectId, new TaskRequest("Blocker", "Pending", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        TaskRequest doneBlockedReq = new TaskRequest(
                "Premature Done", "Cannot start done", TaskStatus.DONE, TaskPriority.MEDIUM, null, null, null, Collections.singletonList(blockerId)
        );
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(doneBlockedReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        Long childId = createTask(projectId, new TaskRequest("Child", "Sub", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, blockerId, Collections.singletonList(blockerId)));

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertEquals(0, taskRepository.findByProjectId(projectId).size());
        mockMvc.perform(get("/api/tasks/" + childId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void dependencyAndSubtaskEndpoints_errorAndAuthChecks() throws Exception {
        Long taskId = createTask(projectId, new TaskRequest("Existing Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        mockMvc.perform(get("/api/tasks/" + taskId + "/subtasks"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/" + taskId + "/blockers"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/tasks/99999/subtasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Sub", "Desc", TaskStatus.TODO, null, null))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/99999/subtasks")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/tasks/" + taskId + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskDependencyRequest(99999L))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/tasks/" + taskId + "/blockers/99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/tasks/" + taskId + "/blockers")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
