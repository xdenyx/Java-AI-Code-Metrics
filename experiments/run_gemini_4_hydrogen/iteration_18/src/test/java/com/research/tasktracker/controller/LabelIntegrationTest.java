package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskLabelsRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDate;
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
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LabelIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private LabelRepository labelRepository;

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

        User admin = new User("Admin", "label-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("label-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Member", "label-member@team.com", "member123"))))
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
                task.getLabels().clear();
                task.setSprint(null);
                task.setParentTask(null);
                task.getBlockedBy().clear();
            }
            taskRepository.saveAll(allTasks);
            taskRepository.flush();
            auditLogRepository.deleteAll();
            labelRepository.deleteAll();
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

    private Long createLabel(Long projectId, String name, String color) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest(name, color))))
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
    void labelCrudTaggingSearchAndStats_shouldWorkEndToEnd() throws Exception {
        Long bugId = createLabel(projectAId, "Bug", "#ff0000");
        Long backendId = createLabel(projectAId, "Backend", "#0000ff");
        Long securityId = createLabel(projectAId, "Security", "#ffa500");
        createLabel(projectBId, "Bug", "#00ff00");

        mockMvc.perform(get("/api/projects/" + projectAId + "/labels")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].name", is("Backend")))
                .andExpect(jsonPath("$[0].color", is("#0000FF")))
                .andExpect(jsonPath("$[1].name", is("Bug")))
                .andExpect(jsonPath("$[2].name", is("Security")));

        mockMvc.perform(put("/api/labels/" + securityId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("SecOps", "#112233"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("SecOps")))
                .andExpect(jsonPath("$.color", is("#112233")));

        TaskRequest t1Req = new TaskRequest(
                "Fix Auth Bug", "Critical", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().minusDays(1), null,
                null, null, null, null, Arrays.asList(bugId, backendId)
        );
        Long task1Id = createTask(projectAId, t1Req);

        Long task2Id = createTask(projectAId, new TaskRequest("API Optimization", "Speed up", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(3), null));
        mockMvc.perform(post("/api/tasks/" + task2Id + "/labels/" + backendId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelIds", contains(backendId.intValue())));

        Long task3Id = createTask(projectAId, new TaskRequest("UI Glitch", "Minor", TaskStatus.DONE, TaskPriority.LOW, LocalDate.now().minusDays(2), null));
        mockMvc.perform(put("/api/tasks/" + task3Id + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskLabelsRequest(Collections.singletonList(bugId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelIds", contains(bugId.intValue())));

        createTask(projectAId, new TaskRequest("Unlabeled Chore", "Cleanup", TaskStatus.TODO, TaskPriority.LOW, null, null));

        mockMvc.perform(get("/api/tasks/" + task1Id + "/labels")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", is("Backend")))
                .andExpect(jsonPath("$[1].name", is("Bug")));

        mockMvc.perform(get("/api/tasks")
                        .param("labelIds", bugId + "," + backendId)
                        .param("labelMode", "OR")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(task1Id.intValue(), task2Id.intValue(), task3Id.intValue())));

        mockMvc.perform(get("/api/tasks")
                        .param("labelIds", bugId + "," + backendId)
                        .param("labelMode", "AND")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(task1Id.intValue())));

        mockMvc.perform(get("/api/projects/" + projectAId + "/tasks/search")
                        .param("labelNames", "bug,BACKEND")
                        .param("labelMode", "AND")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Fix Auth Bug")));

        mockMvc.perform(get("/api/projects/" + projectAId + "/tasks/search")
                        .param("labelNames", "bug")
                        .param("status", "DONE")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(task3Id.intValue())));

        mockMvc.perform(get("/api/projects/" + projectAId + "/labels/stats")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectAId.intValue())))
                .andExpect(jsonPath("$.totalLabels", is(3)))
                .andExpect(jsonPath("$.totalTasks", is(4)))
                .andExpect(jsonPath("$.labeledTaskCount", is(3)))
                .andExpect(jsonPath("$.unlabeledTaskCount", is(1)))
                .andExpect(jsonPath("$.labelStats", hasSize(3)))
                .andExpect(jsonPath("$.labelStats[0].name", is("Backend")))
                .andExpect(jsonPath("$.labelStats[0].taskCount", is(2)))
                .andExpect(jsonPath("$.labelStats[0].todoCount", is(1)))
                .andExpect(jsonPath("$.labelStats[0].inProgressCount", is(1)))
                .andExpect(jsonPath("$.labelStats[0].overdueCount", is(1)))
                .andExpect(jsonPath("$.labelStats[0].usagePercentage", is(50.0)))
                .andExpect(jsonPath("$.labelStats[1].name", is("Bug")))
                .andExpect(jsonPath("$.labelStats[1].taskCount", is(2)))
                .andExpect(jsonPath("$.labelStats[1].doneCount", is(1)))
                .andExpect(jsonPath("$.labelStats[2].name", is("SecOps")))
                .andExpect(jsonPath("$.labelStats[2].taskCount", is(0)));

        mockMvc.perform(delete("/api/tasks/" + task1Id + "/labels/" + bugId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + task1Id)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelIds", contains(backendId.intValue())));

        mockMvc.perform(delete("/api/labels/" + backendId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/labels/" + backendId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tasks/" + task1Id)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelIds", hasSize(0)));

        List<AuditLog> labelLogs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("Label", backendId);
        assertEquals(2, labelLogs.size());
        assertEquals(AuditAction.CREATE, labelLogs.get(0).getAction());
        assertEquals(AuditAction.DELETE, labelLogs.get(1).getAction());

        mockMvc.perform(delete("/api/projects/" + projectAId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertTrue(labelRepository.findByProjectIdOrderByNameAscIdAsc(projectAId).isEmpty());
    }

    @Test
    void labelEndpoints_validationConflictsAndErrorHandling() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectAId + "/labels"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + projectAId + "/labels/stats"))
                .andExpect(status().isUnauthorized());

        Long labelAId = createLabel(projectAId, "Bug", "#FF0000");
        Long labelBId = createLabel(projectBId, "OtherBug", "#00FF00");
        Long taskAId = createTask(projectAId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        mockMvc.perform(post("/api/projects/" + projectAId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("bug", "#123456"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        mockMvc.perform(post("/api/projects/" + projectAId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("InvalidColor", "GGGGGG"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/" + projectAId + "/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("", "#FF0000"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/99999/labels")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("Missing", "#FF0000"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/labels/99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/99999/labels/stats")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(post("/api/tasks/" + taskAId + "/labels/" + labelBId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/tasks/" + taskAId + "/labels/" + labelAId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + taskAId + "/labels/" + labelAId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        mockMvc.perform(delete("/api/tasks/" + taskAId + "/labels/99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks")
                        .param("labelMode", "INVALID_MODE")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }
}
