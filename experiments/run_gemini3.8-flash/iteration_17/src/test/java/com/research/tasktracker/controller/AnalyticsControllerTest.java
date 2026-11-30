package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long sprintId;
    private Long taskId;
    private String token;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("analytics_admin", "analytics_admin@test.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.token = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Web Analytics Project", "Endpoints test");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(projectRes, "$.id")).longValue();

        SprintRequest sprintRequest = new SprintRequest("Analytics Sprint 1", "Goal", LocalDate.now(), LocalDate.now().plusDays(7));
        String sprintRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sprintRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.sprintId = ((Number) com.jayway.jsonpath.JsonPath.read(sprintRes, "$.id")).longValue();

        TaskRequest taskRequest = new TaskRequest(
                "Analytics Task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.now().plusDays(3),
                "analyst_worker@test.com",
                null,
                null,
                8.0
        );
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.taskId = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.id")).longValue();

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + taskId)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testGetProjectVelocityEndpoint() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/velocity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.projectName", is("Web Analytics Project")))
                .andExpect(jsonPath("$.totalSprintsCount", is(1)))
                .andExpect(jsonPath("$.sprintVelocities", hasSize(1)));

        mockMvc.perform(get("/api/projects/" + projectId + "/velocity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testGetSprintBurndownEndpoint() throws Exception {
        mockMvc.perform(get("/api/sprints/" + sprintId + "/analytics/burndown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprintId.intValue())))
                .andExpect(jsonPath("$.sprintName", is("Analytics Sprint 1")))
                .andExpect(jsonPath("$.totalTasks", is(1)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(8.0)))
                .andExpect(jsonPath("$.dataPoints", hasSize(8)))
                .andExpect(jsonPath("$.dataPoints[0].idealRemainingHours", is(8.0)));

        mockMvc.perform(get("/api/projects/" + projectId + "/sprints/" + sprintId + "/burndown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprintId.intValue())));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testGetProjectLeadTimeEndpoint() throws Exception {
        TaskRequest doneTask = new TaskRequest("Done Task", "Desc", TaskStatus.DONE, TaskPriority.URGENT, null, null);
        doneTask.setResolutionComment("Resolved");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(doneTask)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/lead-time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.completedTaskCount", is(1)))
                .andExpect(jsonPath("$.averageLeadTimeHours", notNullValue()))
                .andExpect(jsonPath("$.taskLeadTimes", hasSize(1)));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testGetProjectWorkloadEndpoint() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(4.0, LocalDate.now(), "Log"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/workload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.totalTasks", is(1)))
                .andExpect(jsonPath("$.totalEstimatedHours", is(8.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(4.0)))
                .andExpect(jsonPath("$.totalRemainingHours", is(4.0)))
                .andExpect(jsonPath("$.assigneeWorkloads", hasSize(1)))
                .andExpect(jsonPath("$.assigneeWorkloads[0].assigneeEmail", is("analyst_worker@test.com")))
                .andExpect(jsonPath("$.assigneeWorkloads[0].openTasks", is(1)));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testGetProjectAnalyticsSummaryEndpoint() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.velocity", notNullValue()))
                .andExpect(jsonPath("$.leadTime", notNullValue()))
                .andExpect(jsonPath("$.workload", notNullValue()));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testNonExistentProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/analytics/velocity"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/999999/analytics/lead-time"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/projects/999999/analytics/workload"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "analytics_admin", roles = {"ADMIN"})
    public void testNonExistentSprintBurndownReturns404() throws Exception {
        mockMvc.perform(get("/api/sprints/999999/analytics/burndown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testUnauthenticatedCannotAccessAnalyticsEndpoints() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/velocity"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sprints/" + sprintId + "/analytics/burndown"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/lead-time"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/projects/" + projectId + "/analytics/workload"))
                .andExpect(status().isUnauthorized());
    }
}
