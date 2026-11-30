package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateProjectOwnerRequest;
import com.research.tasktracker.dto.UpdateTaskStatusRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.SimulatedEmailService;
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
class SlaPolicyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SlaPolicyRepository slaPolicyRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SimulatedEmailService simulatedEmailService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private String adminToken;
    private String memberToken;
    private Long projectId;

    @BeforeEach
    void setUp() throws Exception {
        cleanUpDatabase();

        User admin = new User("Admin", "sla-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("sla-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Member", "sla-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        MvcResult projectResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("SLA Project", "SLA tracking", "owner@team.com"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerEmail", is("owner@team.com")))
                .andReturn();
        projectId = objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();
    }

    private void cleanUpDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            simulatedEmailService.clear();
            notificationRepository.deleteAll();
            auditLogRepository.deleteAll();
            List<Task> tasks = taskRepository.findAll();
            for (Task t : tasks) {
                t.setSprint(null);
                t.setParentTask(null);
                t.getBlockedBy().clear();
                t.getLabels().clear();
            }
            taskRepository.saveAll(tasks);
            taskRepository.flush();
            slaPolicyRepository.deleteAll();
            projectRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    private Long createTask(String title, TaskStatus status, TaskPriority priority, String assigneeEmail) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(title, "Desc", status, priority, null, assigneeEmail))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void slaPolicyCrudAndBreachEscalation_shouldWorkEndToEnd() throws Exception {
        MvcResult p1Result = mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 2, 24))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.startWithinHours", is(2)))
                .andExpect(jsonPath("$.resolveWithinHours", is(24)))
                .andExpect(jsonPath("$.autoEscalatePriority", is(true)))
                .andExpect(jsonPath("$.reassignToOwner", is(true)))
                .andReturn();
        Long urgentPolicyId = objectMapper.readTree(p1Result.getResponse().getContentAsString()).get("id").asLong();

        MvcResult p2Result = mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.HIGH, 4, 48))))
                .andExpect(status().isCreated())
                .andReturn();
        Long highPolicyId = objectMapper.readTree(p2Result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies/" + urgentPolicyId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority", is("URGENT")));

        mockMvc.perform(put("/api/projects/" + projectId + "/sla-policies/" + highPolicyId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.HIGH, 3, 36))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startWithinHours", is(3)))
                .andExpect(jsonPath("$.resolveWithinHours", is(36)));

        Long unstartedHighTaskId = createTask("High Unstarted", TaskStatus.TODO, TaskPriority.HIGH, "dev1@team.com");
        Long startedUrgentTaskId = createTask("Urgent Started", TaskStatus.TODO, TaskPriority.URGENT, "dev2@team.com");
        mockMvc.perform(patch("/api/tasks/" + startedUrgentTaskId + "/status")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskStatusRequest(TaskStatus.IN_PROGRESS))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt", notNullValue()));

        LocalDateTime fourHoursLater = LocalDateTime.now().plusHours(4);
        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies/check")
                        .param("referenceTime", fourHoursLater.toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluatedTaskCount", is(2)))
                .andExpect(jsonPath("$.breachedTaskCount", is(1)))
                .andExpect(jsonPath("$.breaches[0].taskId", is(unstartedHighTaskId.intValue())))
                .andExpect(jsonPath("$.breaches[0].breachReason", is("START_SLA_BREACHED")))
                .andExpect(jsonPath("$.breaches[0].previousPriority", is("HIGH")))
                .andExpect(jsonPath("$.breaches[0].newPriority", is("URGENT")))
                .andExpect(jsonPath("$.breaches[0].newAssigneeEmail", is("owner@team.com")))
                .andExpect(jsonPath("$.breaches[0].escalated", is(true)))
                .andExpect(jsonPath("$.breaches[0].reassigned", is(true)));

        mockMvc.perform(get("/api/tasks/" + unstartedHighTaskId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.assigneeEmail", is("owner@team.com")))
                .andExpect(jsonPath("$.slaBreached", is(true)))
                .andExpect(jsonPath("$.slaBreachedAt", notNullValue()));

        mockMvc.perform(patch("/api/projects/" + projectId + "/owner")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProjectOwnerRequest("new-owner@team.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerEmail", is("new-owner@team.com")));

        LocalDateTime thirtyHoursLater = LocalDateTime.now().plusHours(30);
        mockMvc.perform(post("/api/sla-policies/check")
                        .param("referenceTime", thirtyHoursLater.toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.breachedTaskCount", is(1)))
                .andExpect(jsonPath("$.breaches[0].taskId", is(startedUrgentTaskId.intValue())))
                .andExpect(jsonPath("$.breaches[0].breachReason", is("RESOLUTION_SLA_BREACHED")))
                .andExpect(jsonPath("$.breaches[0].newAssigneeEmail", is("new-owner@team.com")));

        mockMvc.perform(delete("/api/projects/" + projectId + "/sla-policies/" + highPolicyId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies/" + highPolicyId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound());

        List<AuditLog> policyLogs = auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("SlaPolicy", highPolicyId);
        assertEquals(3, policyLogs.size());
        assertEquals(AuditAction.CREATE, policyLogs.get(0).getAction());
        assertEquals(AuditAction.UPDATE, policyLogs.get(1).getAction());
        assertEquals(AuditAction.DELETE, policyLogs.get(2).getAction());
        assertTrue(notificationRepository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc("owner@team.com").size() >= 1);
    }

    @Test
    void slaPolicyEndpoints_authorizationValidationConflictsAndNotFound_shouldReturnExpectedStatuses() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 2, 24))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies/check")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/sla-policies/check")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(patch("/api/projects/" + projectId + "/owner")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProjectOwnerRequest("x@team.com"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 10, 5))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 0, 24))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 2, 24))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.URGENT, 1, 12))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        mockMvc.perform(post("/api/projects/99999/sla-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.LOW, 4, 24))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies/99999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(post("/api/projects/99999/sla-policies/check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
