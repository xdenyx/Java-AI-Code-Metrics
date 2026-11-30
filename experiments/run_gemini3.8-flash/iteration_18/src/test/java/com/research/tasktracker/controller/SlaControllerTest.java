package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class SlaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskRepository taskRepository;

    private Long projectId;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("sla_admin", "sla_admin@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        RegisterRequest memberReg = new RegisterRequest("sla_member", "sla_member@example.com", "password123", "MEMBER");
        String memberRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberReg)))
                .andReturn().getResponse().getContentAsString();
        this.memberToken = com.jayway.jsonpath.JsonPath.read(memberRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("SLA Web Project", "Testing endpoints", "owner_sla@example.com");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();
    }

    @Test
    public void testAdminCanCreateSlaPolicySuccess() throws Exception {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 2, 24);

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.responseTimeHours", is(2)))
                .andExpect(jsonPath("$.resolutionTimeHours", is(24)));
    }

    @Test
    public void testMemberCannotCreateSlaPolicyReturns403() throws Exception {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.HIGH, 4, 48);

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    public void testCreateSlaPolicyValidationFailureReturns400() throws Exception {
        // Negative hours
        SlaPolicyRequest invalidRequest = new SlaPolicyRequest(TaskPriority.MEDIUM, -1, 10);

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testCreateSlaPolicyResponseExceedsResolutionReturns400() throws Exception {
        SlaPolicyRequest invalidOrder = new SlaPolicyRequest(TaskPriority.LOW, 50, 20);

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidOrder)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Response time cannot exceed resolution time")));
    }

    @Test
    public void testCreateSlaPolicyNonExistentProjectReturns404() throws Exception {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 2, 24);

        mockMvc.perform(post("/api/projects/999999/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testGetSlaPoliciesAndById() throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.HIGH, 4, 24))))
                .andExpect(status().isCreated());

        String res2 = mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.MEDIUM, 8, 48))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long policy2Id = ((Number) com.jayway.jsonpath.JsonPath.read(res2, "$.id")).longValue();

        // Member can read policies
        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies/" + policy2Id)
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(policy2Id.intValue())))
                .andExpect(jsonPath("$.priority", is("MEDIUM")));
    }

    @Test
    public void testUpdateAndDeleteSlaPolicy() throws Exception {
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.LOW, 24, 72))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long policyId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        // Update
        mockMvc.perform(put("/api/projects/" + projectId + "/sla-policies/" + policyId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.LOW, 12, 48))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseTimeHours", is(12)))
                .andExpect(jsonPath("$.resolutionTimeHours", is(48)));

        // Delete
        mockMvc.perform(delete("/api/projects/" + projectId + "/sla-policies/" + policyId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies/" + policyId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testTriggerBreachCheckEndpointEscalatesAndReassigns() throws Exception {
        // Define SLA rule for HIGH (start within 2h, resolve within 24h)
        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.HIGH, 2, 24))))
                .andExpect(status().isCreated());

        // Create task with HIGH priority
        TaskRequest taskReq = new TaskRequest("SLA Breach Endpoint Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(2), "dev@corp.com");
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskId = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.id")).longValue();

        // Backdate task creation to 4 hours ago
        Task task = taskRepository.findById(taskId).orElseThrow();
        task.setCreatedAt(LocalDateTime.now().minusHours(4));
        taskRepository.save(task);

        // Trigger SLA breach check endpoint
        mockMvc.perform(post("/api/projects/" + projectId + "/sla/check-breaches")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskId.intValue())))
                .andExpect(jsonPath("$[0].priority", is("URGENT")))
                .andExpect(jsonPath("$[0].assigneeEmail", is("owner_sla@example.com")))
                .andExpect(jsonPath("$[0].slaBreached", is(true)))
                .andExpect(jsonPath("$[0].escalated", is(true)));

        // Check breached tasks list endpoint
        mockMvc.perform(get("/api/projects/" + projectId + "/sla/breached-tasks")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskId.intValue())));
    }

    @Test
    public void testUnauthenticatedCannotAccessSlaEndpoints() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/sla-policies"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/projects/" + projectId + "/sla-policies")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SlaPolicyRequest(TaskPriority.LOW, 10, 20))))
                .andExpect(status().isUnauthorized());
    }
}
