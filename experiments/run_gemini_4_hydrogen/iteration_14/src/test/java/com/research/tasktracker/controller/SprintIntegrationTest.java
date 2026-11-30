package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssignSprintRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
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
import org.springframework.transaction.support.TransactionTemplate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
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
class SprintIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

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
    private Long projectAId;
    private Long projectBId;

    @BeforeEach
    void setUp() throws Exception {
        cleanUpDatabase();

        User admin = new User("Admin", "sprint-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("sprint-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Member", "sprint-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        projectAId = createProject("Project Alpha");
        projectBId = createProject("Project Beta");
    }

    private void cleanUpDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            List<Task> allTasks = taskRepository.findAll();
            for (Task task : allTasks) {
                task.setSprint(null);
                task.setParentTask(null);
                task.getBlockedBy().clear();
            }
            taskRepository.saveAll(allTasks);
            taskRepository.flush();
            auditLogRepository.deleteAll();
            sprintRepository.deleteAll();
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

    private Long createSprint(Long projectId, String name, LocalDate start, LocalDate end) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(name, "Sprint goal", start, end))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long projectId, TaskRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void sprintLifecycle_singleActivePerProject_andAutoMoveUnfinishedToBacklogOnComplete() throws Exception {
        Long s1Id = createSprint(projectAId, "Sprint 1", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        Long s2Id = createSprint(projectAId, "Sprint 2", LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 28));
        Long b1Id = createSprint(projectBId, "Beta Sprint 1", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));

        mockMvc.perform(get("/api/projects/" + projectAId + "/sprints")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status", is("PLANNED")))
                .andExpect(jsonPath("$[1].status", is("PLANNED")));

        mockMvc.perform(patch("/api/sprints/" + s1Id + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")));

        mockMvc.perform(patch("/api/sprints/" + s2Id + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/sprints/" + b1Id + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")));

        TaskRequest doneReq = new TaskRequest("Completed Work", "Finished", TaskStatus.DONE, TaskPriority.HIGH, null, null, null, null, null, s1Id);
        Long doneTaskId = createTask(projectAId, doneReq);

        TaskRequest wipReq = new TaskRequest("In Progress Work", "Ongoing", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, null, null, null, null, s1Id);
        Long wipTaskId = createTask(projectAId, wipReq);

        Long todoTaskId = createTask(projectAId, new TaskRequest("Todo Work", "Needs assignment", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));
        Long backlogOnlyId = createTask(projectAId, new TaskRequest("Backlog Only", "Not in sprint", TaskStatus.TODO, TaskPriority.LOW, null, null));

        mockMvc.perform(patch("/api/tasks/" + todoTaskId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(s1Id))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(s1Id.intValue())))
                .andExpect(jsonPath("$.sprintName", is("Sprint 1")));

        mockMvc.perform(get("/api/sprints/" + s1Id + "/tasks")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/backlog")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(backlogOnlyId.intValue())));

        mockMvc.perform(get("/api/tasks")
                        .param("sprintId", s1Id.toString())
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/tasks/search")
                        .param("backlog", "true")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(backlogOnlyId.intValue())));

        mockMvc.perform(patch("/api/sprints/" + s1Id + "/complete")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.completedAt", notNullValue()))
                .andExpect(jsonPath("$.totalTasks", is(1)))
                .andExpect(jsonPath("$.completedTasks", is(1)))
                .andExpect(jsonPath("$.taskIds", contains(doneTaskId.intValue())))
                .andExpect(jsonPath("$.movedToBacklogTaskIds", contains(wipTaskId.intValue(), todoTaskId.intValue())));

        mockMvc.perform(get("/api/sprints/" + s1Id + "/tasks")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(doneTaskId.intValue())));

        mockMvc.perform(get("/api/tasks/" + wipTaskId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", nullValue()));

        mockMvc.perform(get("/api/projects/" + projectAId + "/backlog")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(wipTaskId.intValue(), todoTaskId.intValue(), backlogOnlyId.intValue())));

        mockMvc.perform(patch("/api/sprints/" + s2Id + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")));

        mockMvc.perform(put("/api/sprints/" + s2Id)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(
                                "Sprint 2 Updated", "Updated goal", LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 30)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Sprint 2 Updated")))
                .andExpect(jsonPath("$.endDate", is("2026-07-30")));

        mockMvc.perform(patch("/api/tasks/" + wipTaskId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(s2Id))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(s2Id.intValue())));

        mockMvc.perform(patch("/api/tasks/" + wipTaskId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", nullValue()));

        mockMvc.perform(get("/api/projects/" + projectAId + "/sprints")
                        .param("status", "COMPLETED")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(s1Id.intValue())));

        List<AuditLog> logs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("Sprint", s1Id);
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.CREATE));
        assertTrue(logs.stream().anyMatch(l -> l.getAction() == AuditAction.UPDATE && l.getDetails().contains("Completed sprint")));
    }

    @Test
    void sprintValidationAuthorizationAndDelete_shouldEnforceRulesAndReturnExpectedStatuses() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectAId + "/sprints"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/backlog"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/projects/" + projectAId + "/sprints")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(
                                "Bad Dates", "Goal", LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 10)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/" + projectAId + "/sprints")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(
                                "", "Goal", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/99999/sprints")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(
                                "Missing Proj", "Goal", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/sprints/99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        Long sprintAId = createSprint(projectAId, "Sprint A", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 14));
        Long sprintBId = createSprint(projectBId, "Sprint B", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 14));
        Long taskAId = createTask(projectAId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        mockMvc.perform(patch("/api/sprints/" + sprintAId + "/complete")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/tasks/" + taskAId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(sprintBId))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/sprints/" + sprintAId + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/tasks/" + taskAId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(sprintAId))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/sprints/" + sprintAId + "/complete")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/tasks/" + taskAId + "/sprint")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignSprintRequest(sprintAId))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/sprints/" + sprintAId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SprintRequest(
                                "Edit Completed", "Goal", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 14)))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/sprints/" + sprintAId + "/start")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/sprints/" + sprintBId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        Long taskBId = createTask(projectBId, new TaskRequest("Task B", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, null, null, null, sprintBId));

        mockMvc.perform(delete("/api/sprints/" + sprintBId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sprints/" + sprintBId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + taskBId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", nullValue()));

        mockMvc.perform(delete("/api/projects/" + projectAId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertEquals(0, sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(projectAId).size());
    }
}