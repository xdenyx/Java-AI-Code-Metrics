package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskStatusTransitionRequest;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class WorkflowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("wf_admin", "wf_admin@test.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Workflow Web Project", "For state machine testing");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest taskRequest = new TaskRequest("Workflow Task", "Testing endpoints", TaskStatus.BACKLOG, null, "member@example.com");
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
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testTransitionEndpointMemberAllowedFlow() throws Exception {
        // BACKLOG -> TODO
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.TODO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("TODO")));

        // TODO -> IN_PROGRESS
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_PROGRESS")));

        // IN_PROGRESS -> IN_REVIEW
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.IN_REVIEW))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_REVIEW")));

        // IN_REVIEW -> DONE with comment
        TaskStatusTransitionRequest doneReq = new TaskStatusTransitionRequest(TaskStatus.DONE, "Approved and verified");
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(doneReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")))
                .andExpect(jsonPath("$.resolutionComment", is("Approved and verified")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testTransitionToBlockedRequiresCommentFailsWith400() throws Exception {
        // First move to TODO then IN_PROGRESS
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.TODO))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS))))
                .andExpect(status().isOk());

        // Moving to BLOCKED without comment
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.BLOCKED, ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Resolution comment is required when moving to BLOCKED")));

        // Moving to BLOCKED with comment
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.BLOCKED, "Waiting for db credentials"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("BLOCKED")))
                .andExpect(jsonPath("$.resolutionComment", is("Waiting for db credentials")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberDisallowedTransitionFailsWith400() throws Exception {
        // Trying to jump directly from BACKLOG to DONE
        TaskStatusTransitionRequest invalid = new TaskStatusTransitionRequest(TaskStatus.DONE, "Skipping all steps");
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("is not allowed for role MEMBER")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberCannotTransitionToArchivedReturns400() throws Exception {
        TaskStatusTransitionRequest archiveReq = new TaskStatusTransitionRequest(TaskStatus.ARCHIVED);
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(archiveReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("is not allowed for role MEMBER")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testAdminCanArchiveAndUnarchive() throws Exception {
        TaskStatusTransitionRequest archiveReq = new TaskStatusTransitionRequest(TaskStatus.ARCHIVED);
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(archiveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ARCHIVED")));

        TaskStatusTransitionRequest restoreReq = new TaskStatusTransitionRequest(TaskStatus.BACKLOG);
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(restoreReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("BACKLOG")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testGetAllowedTransitionsEndpoint() throws Exception {
        mockMvc.perform(get("/api/tasks/" + taskId + "/allowed-transitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("TODO")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testTransitionToSameStatusReturns400() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.BACKLOG))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Task is already in status BACKLOG")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testTransitionNonExistentTaskReturns404() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.TODO))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testUnauthenticatedCannotTransition() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskStatusTransitionRequest(TaskStatus.TODO))))
                .andExpect(status().isUnauthorized());
    }
}
