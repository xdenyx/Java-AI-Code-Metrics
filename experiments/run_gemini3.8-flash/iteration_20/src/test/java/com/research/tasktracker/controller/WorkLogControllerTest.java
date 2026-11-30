package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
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
public class WorkLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("admin_wl", "admin_wl@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("WorkLog Controller Project", "Testing work log endpoints");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest taskRequest = new TaskRequest(
                "Time Tracking Task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.now().plusDays(4),
                "dev@example.com",
                null,
                null,
                10.0
        );
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number taskIdNum = com.jayway.jsonpath.JsonPath.read(taskRes, "$.id");
        this.taskId = taskIdNum.longValue();
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testCreateWorkLogEndpointSuccess() throws Exception {
        WorkLogRequest request = new WorkLogRequest(4.5, LocalDate.now(), "Implemented data layer");

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.hoursSpent", is(4.5)))
                .andExpect(jsonPath("$.workDate", is(LocalDate.now().toString())))
                .andExpect(jsonPath("$.description", is("Implemented data layer")))
                .andExpect(jsonPath("$.userUsername", is("user_dev")));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testCreateWorkLogFutureDateFailsWith400() throws Exception {
        WorkLogRequest request = new WorkLogRequest(3.0, LocalDate.now().plusDays(2), "Future log");

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Cannot log work for a future date")));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testCreateWorkLogInNonExistentTaskReturns404() throws Exception {
        WorkLogRequest request = new WorkLogRequest(2.0, LocalDate.now(), "Desc");

        mockMvc.perform(post("/api/tasks/999999/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testGetWorkLogsListEndpoint() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, LocalDate.now().minusDays(1), "Log 1"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(3.5, LocalDate.now(), "Log 2"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testGetTaskAndProjectTimeSummaryEndpoints() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(4.0, LocalDate.now(), "Logged 4 hours"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + taskId + "/time-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.estimatedHours", is(10.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(4.0)))
                .andExpect(jsonPath("$.remainingHours", is(6.0)))
                .andExpect(jsonPath("$.workLogCount", is(1)));

        mockMvc.perform(get("/api/projects/" + projectId + "/time-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.totalEstimatedHours", is(10.0)))
                .andExpect(jsonPath("$.totalLoggedHours", is(4.0)))
                .andExpect(jsonPath("$.remainingHours", is(6.0)))
                .andExpect(jsonPath("$.taskSummaries", hasSize(1)));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testUpdateWorkLogByAuthorReturns200() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, LocalDate.now(), "Before update"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number wlIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long workLogId = wlIdNum.longValue();

        mockMvc.perform(put("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(3.0, LocalDate.now(), "After update"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hoursSpent", is(3.0)))
                .andExpect(jsonPath("$.description", is("After update")));
    }

    @Test
    @WithMockUser(username = "user_other", roles = {"MEMBER"})
    public void testUpdateWorkLogByOtherMemberReturns403() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("user_dev").roles("MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(2.0, LocalDate.now(), "User dev note"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number wlIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long workLogId = wlIdNum.longValue();

        mockMvc.perform(put("/api/tasks/" + taskId + "/work-logs/" + workLogId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(3.0, LocalDate.now(), "Tampering"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @WithMockUser(username = "user_dev", roles = {"MEMBER"})
    public void testDeleteWorkLogByAuthorReturns204() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(1.5, LocalDate.now(), "Delete me"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number wlIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long workLogId = wlIdNum.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/work-logs/" + workLogId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs/" + workLogId))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testUnauthenticatedCannotAccessWorkLogs() throws Exception {
        mockMvc.perform(get("/api/tasks/" + taskId + "/work-logs"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/tasks/" + taskId + "/work-logs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WorkLogRequest(1.0, LocalDate.now(), "Unauth"))))
                .andExpect(status().isUnauthorized());
    }
}
