package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateUserRoleRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuditLogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String memberToken;
    private Long memberId;

    @BeforeEach
    void setUp() throws Exception {
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Audit Admin", "audit-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("audit-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Audit Member", "audit-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();
        memberId = userRepository.findByEmailIgnoreCase("audit-member@team.com").orElseThrow().getId();
    }

    @Test
    void userRegistrationAndRoleUpdate_shouldCreateAuditLogsWithPrincipalDetails() throws Exception {
        List<AuditLog> userLogs = auditLogRepository
                .findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("User", memberId);
        assertEquals(1, userLogs.size());
        assertEquals(AuditAction.CREATE, userLogs.get(0).getAction());
        assertEquals("audit-member@team.com", userLogs.get(0).getPrincipal());
        assertEquals("ROLE_MEMBER", userLogs.get(0).getPrincipalRoles());
        assertNotNull(userLogs.get(0).getTimestamp());

        mockMvc.perform(patch("/api/users/" + memberId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRoleRequest(Role.ADMIN))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/audit-logs/entity/User/" + memberId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].action", is("CREATE")))
                .andExpect(jsonPath("$[0].principal", is("audit-member@team.com")))
                .andExpect(jsonPath("$[1].action", is("UPDATE")))
                .andExpect(jsonPath("$[1].principal", is("audit-admin@team.com")))
                .andExpect(jsonPath("$[1].principalRoles", is("ROLE_ADMIN")))
                .andExpect(jsonPath("$[1].timestamp", notNullValue()));
    }

    @Test
    void projectAndTaskModifications_shouldCreateAuditLogsForEveryStateChange() throws Exception {
        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Audit Project", "Track changes"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Audit Project v2", "Updated"))))
                .andExpect(status().isOk());

        LocalDate dueDate = LocalDate.now().plusDays(15);
        MvcResult taskResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Audit Task", "Desc", TaskStatus.TODO, dueDate, null))))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/tasks/" + taskId + "/assign")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignTaskRequest("dev@team.com"))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Audit Task v2", "Desc 2", TaskStatus.DONE, dueDate, "dev@team.com"))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/audit-logs/entity/Project/" + projectId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].action", is("CREATE")))
                .andExpect(jsonPath("$[0].principal", is("audit-admin@team.com")))
                .andExpect(jsonPath("$[1].action", is("UPDATE")))
                .andExpect(jsonPath("$[1].principal", is("audit-member@team.com")))
                .andExpect(jsonPath("$[1].principalRoles", is("ROLE_MEMBER")))
                .andExpect(jsonPath("$[2].action", is("DELETE")))
                .andExpect(jsonPath("$[2].principal", is("audit-admin@team.com")));

        mockMvc.perform(get("/api/audit-logs/entity/Task/" + taskId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].action", is("CREATE")))
                .andExpect(jsonPath("$[1].action", is("UPDATE")))
                .andExpect(jsonPath("$[2].action", is("UPDATE")))
                .andExpect(jsonPath("$[2].principal", is("audit-admin@team.com")))
                .andExpect(jsonPath("$[3].action", is("DELETE")))
                .andExpect(jsonPath("$[3].principal", is("audit-member@team.com")));
    }

    @Test
    void deleteProjectWithTasks_shouldLogCascadeTaskDeletionsAndProjectDeletion() throws Exception {
        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Cascade Project", "Has tasks"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

        MvcResult taskResult = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest("Cascaded Task", "Desc", TaskStatus.TODO, null, null))))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/audit-logs")
                        .param("entityType", "Task")
                        .param("entityId", taskId.toString())
                        .param("action", "DELETE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].principal", is("audit-admin@team.com")));
    }

    @Test
    void readOnlyOperations_shouldNotCreateAuditLogs() throws Exception {
        long initialCount = auditLogRepository.count();

        mockMvc.perform(get("/api/projects")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("audit-member@team.com", "member123"))))
                .andExpect(status().isOk());

        assertEquals(initialCount, auditLogRepository.count());
    }

    @Test
    void auditLogEndpoints_authorizationAndErrorHandling() throws Exception {
        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(get("/api/audit-logs/entity/User/" + memberId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/audit-logs/999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/audit-logs")
                        .param("from", "2025-12-10T00:00:00")
                        .param("to", "2025-12-01T00:00:00")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/audit-logs")
                        .param("action", "INVALID_ACTION")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/audit-logs")
                        .param("sort", "unknownField,desc")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/audit-logs")
                        .param("size", "101")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        Long existingAuditId = auditLogRepository.findAll().get(0).getId();
        mockMvc.perform(get("/api/audit-logs/" + existingAuditId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(existingAuditId.intValue())));
    }
}
