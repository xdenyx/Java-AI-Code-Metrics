package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.model.RecurrencePattern;
import com.research.tasktracker.model.TaskPriority;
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
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class RecurringTaskTemplateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private String token;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("tmpl_admin", "tmpl_admin@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.token = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Recurring Templates Controller Project", "Testing endpoints");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(projectRes, "$.id")).longValue();
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testCreateTemplateEndpointSuccess() throws Exception {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Sprint Review Prep",
                "Prepare Sprint Demo",
                RecurrencePattern.WEEKLY,
                2,
                TaskPriority.HIGH,
                "scrum_master@example.com",
                3.0,
                2,
                Arrays.asList("Gather completed tickets", "Create presentation slides", "Send meeting invites")
        );
        request.setNextRunDate(LocalDate.now().plusDays(2));

        mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.name", is("Sprint Review Prep")))
                .andExpect(jsonPath("$.taskTitle", is("Prepare Sprint Demo")))
                .andExpect(jsonPath("$.recurrencePattern", is("WEEKLY")))
                .andExpect(jsonPath("$.recurrenceInterval", is(2)))
                .andExpect(jsonPath("$.priority", is("HIGH")))
                .andExpect(jsonPath("$.assigneeEmail", is("scrum_master@example.com")))
                .andExpect(jsonPath("$.estimatedHours", is(3.0)))
                .andExpect(jsonPath("$.dueInDays", is(2)))
                .andExpect(jsonPath("$.checklist", hasSize(3)));
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testCreateTemplateValidationFailureReturns400() throws Exception {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest("", "", null);

        mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testGetTemplatesAndByIdEndpoints() throws Exception {
        RecurringTaskTemplateRequest r1 = new RecurringTaskTemplateRequest("Template 1", "Task 1", RecurrencePattern.DAILY);
        mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isCreated());

        RecurringTaskTemplateRequest r2 = new RecurringTaskTemplateRequest("Template 2", "Task 2", RecurrencePattern.MONTHLY);
        String res2 = mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long tmpl2Id = ((Number) com.jayway.jsonpath.JsonPath.read(res2, "$.id")).longValue();

        mockMvc.perform(get("/api/projects/" + projectId + "/recurring-templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/recurring-templates/" + tmpl2Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(tmpl2Id.intValue())))
                .andExpect(jsonPath("$.recurrencePattern", is("MONTHLY")));
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testUpdateAndDeleteTemplateEndpoints() throws Exception {
        RecurringTaskTemplateRequest createReq = new RecurringTaskTemplateRequest("Initial Template", "Initial Task", RecurrencePattern.DAILY);
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long templateId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        RecurringTaskTemplateRequest updateReq = new RecurringTaskTemplateRequest("Updated Template", "Updated Task Title", RecurrencePattern.WEEKLY);
        updateReq.setRecurrenceInterval(2);

        mockMvc.perform(put("/api/recurring-templates/" + templateId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Updated Template")))
                .andExpect(jsonPath("$.taskTitle", is("Updated Task Title")))
                .andExpect(jsonPath("$.recurrencePattern", is("WEEKLY")))
                .andExpect(jsonPath("$.recurrenceInterval", is(2)));

        mockMvc.perform(delete("/api/recurring-templates/" + templateId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/recurring-templates/" + templateId))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testTriggerTemplateGeneratesTaskAndChecklistToggling() throws Exception {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Deploy Checklist",
                "Production Deployment",
                RecurrencePattern.DAILY,
                1,
                TaskPriority.URGENT,
                "devops@example.com",
                1.5,
                1,
                Arrays.asList("Smoke test staging", "Apply DB migrations", "Switch DNS")
        );
        String templateRes = mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long templateId = ((Number) com.jayway.jsonpath.JsonPath.read(templateRes, "$.id")).longValue();

        // Trigger template
        String taskRes = mockMvc.perform(post("/api/recurring-templates/" + templateId + "/trigger"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Production Deployment")))
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.assigneeEmail", is("devops@example.com")))
                .andExpect(jsonPath("$.recurringTemplateId", is(templateId.intValue())))
                .andExpect(jsonPath("$.checklist", hasSize(3)))
                .andExpect(jsonPath("$.checklist[0].completed", is(false)))
                .andReturn().getResponse().getContentAsString();

        Long taskId = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.id")).longValue();
        Long firstItemId = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.checklist[0].id")).longValue();

        // Toggle checklist item via TaskController endpoint
        mockMvc.perform(patch("/api/tasks/" + taskId + "/checklist/" + firstItemId + "/toggle")
                .param("completed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checklist[0].completed", is(true)));

        // Verify template tasks list endpoint
        mockMvc.perform(get("/api/recurring-templates/" + templateId + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskId.intValue())));
    }

    @Test
    @WithMockUser(username = "tmpl_admin", roles = {"ADMIN"})
    public void testTriggerDueTemplatesEndpoint() throws Exception {
        RecurringTaskTemplateRequest r1 = new RecurringTaskTemplateRequest("Due T1", "Due Task 1", RecurrencePattern.DAILY);
        r1.setNextRunDate(LocalDate.now());
        mockMvc.perform(post("/api/projects/" + projectId + "/recurring-templates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/recurring-templates/trigger")
                .param("asOfDate", LocalDate.now().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Due Task 1")));
    }

    @Test
    public void testUnauthenticatedCannotAccessTemplatesReturns401() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/recurring-templates"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/recurring-templates/1/trigger"))
                .andExpect(status().isUnauthorized());
    }
}
