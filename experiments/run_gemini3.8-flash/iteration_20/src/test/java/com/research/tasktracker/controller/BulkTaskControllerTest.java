package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationMode;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskBlockerRequest;
import com.research.tasktracker.dto.TaskRequest;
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
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class BulkTaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long task1Id;
    private Long task2Id;
    private Long task3Id;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("bulk_admin", "bulk_admin@test.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        RegisterRequest memberReg = new RegisterRequest("bulk_member", "bulk_member@test.com", "password123", "MEMBER");
        String memberRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberReg)))
                .andReturn().getResponse().getContentAsString();
        this.memberToken = com.jayway.jsonpath.JsonPath.read(memberRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Bulk Web Project", "For testing bulk operations");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(projectRes, "$.id")).longValue();

        this.task1Id = createTask("Bulk Task 1", TaskStatus.TODO);
        this.task2Id = createTask("Bulk Task 2", TaskStatus.TODO);
        this.task3Id = createTask("Bulk Task 3", TaskStatus.TODO);
    }

    private Long createTask(String title, TaskStatus status) throws Exception {
        TaskRequest req = new TaskRequest(title, "Desc", status, TaskPriority.MEDIUM, null, "worker@example.com");
        String res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(res, "$.id")).longValue();
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkStatusUpdateBestEffortWithPartialFailureEndpoint() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                Arrays.asList(task1Id, 999999L, task2Id),
                TaskStatus.IN_PROGRESS,
                null,
                BulkOperationMode.BEST_EFFORT
        );

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(3)))
                .andExpect(jsonPath("$.successCount", is(2)))
                .andExpect(jsonPath("$.failureCount", is(1)))
                .andExpect(jsonPath("$.mode", is("BEST_EFFORT")))
                .andExpect(jsonPath("$.results[0].taskId", is(task1Id.intValue())))
                .andExpect(jsonPath("$.results[0].success", is(true)))
                .andExpect(jsonPath("$.results[0].status", is("SUCCESS")))
                .andExpect(jsonPath("$.results[1].taskId", is(999999)))
                .andExpect(jsonPath("$.results[1].success", is(false)))
                .andExpect(jsonPath("$.results[1].status", is("FAILED")))
                .andExpect(jsonPath("$.results[1].statusCode", is(404)))
                .andExpect(jsonPath("$.results[1].errorMessage", containsString("Task not found")))
                .andExpect(jsonPath("$.results[2].taskId", is(task2Id.intValue())))
                .andExpect(jsonPath("$.results[2].success", is(true)));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkStatusUpdateTransactionalModeRollbackEndpoint() throws Exception {
        // Add an uncompleted blocker to task2
        Long blockerId = createTask("Blocker for Task 2", TaskStatus.TODO);
        mockMvc.perform(post("/api/tasks/" + task2Id + "/blockers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskBlockerRequest(blockerId))))
                .andExpect(status().isOk());

        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                Arrays.asList(task1Id, task2Id),
                TaskStatus.DONE,
                "Verified resolution comment",
                BulkOperationMode.TRANSACTIONAL
        );

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(2)))
                .andExpect(jsonPath("$.successCount", is(0)))
                .andExpect(jsonPath("$.failureCount", is(2)))
                .andExpect(jsonPath("$.mode", is("TRANSACTIONAL")))
                .andExpect(jsonPath("$.results[0].success", is(false)))
                .andExpect(jsonPath("$.results[0].status", is("ROLLED_BACK")))
                .andExpect(jsonPath("$.results[1].success", is(false)))
                .andExpect(jsonPath("$.results[1].status", is("FAILED")))
                .andExpect(jsonPath("$.results[1].errorMessage", containsString("is not DONE")));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkStatusUpdateTransactionalModeSuccessEndpoint() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                Arrays.asList(task1Id, task2Id),
                TaskStatus.IN_PROGRESS,
                null,
                BulkOperationMode.TRANSACTIONAL
        );

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(2)))
                .andExpect(jsonPath("$.successCount", is(2)))
                .andExpect(jsonPath("$.failureCount", is(0)))
                .andExpect(jsonPath("$.results[0].success", is(true)))
                .andExpect(jsonPath("$.results[1].success", is(true)));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkReassignEndpoint() throws Exception {
        BulkReassignRequest request = new BulkReassignRequest(
                Arrays.asList(task1Id, task2Id),
                "assigned_lead@corp.com",
                BulkOperationMode.BEST_EFFORT
        );

        mockMvc.perform(post("/api/tasks/bulk/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(2)))
                .andExpect(jsonPath("$.successCount", is(2)))
                .andExpect(jsonPath("$.results[0].task.assigneeEmail", is("assigned_lead@corp.com")))
                .andExpect(jsonPath("$.results[1].task.assigneeEmail", is("assigned_lead@corp.com")));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkLabelsEndpoint() throws Exception {
        String lRes = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("BulkFeature", "#00FF00"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long labelId = ((Number) com.jayway.jsonpath.JsonPath.read(lRes, "$.id")).longValue();

        BulkLabelRequest request = new BulkLabelRequest(
                Arrays.asList(task1Id, task2Id),
                List.of(labelId),
                "ADD",
                BulkOperationMode.BEST_EFFORT
        );

        mockMvc.perform(post("/api/tasks/bulk/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(2)))
                .andExpect(jsonPath("$.successCount", is(2)))
                .andExpect(jsonPath("$.results[0].task.labels[0].name", is("BulkFeature")));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testProjectScopedBulkStatusEndpoint() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                List.of(task1Id),
                TaskStatus.IN_PROGRESS,
                null,
                BulkOperationMode.BEST_EFFORT
        );

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount", is(1)));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testProjectScopedBulkNonExistentProjectReturns404() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                List.of(task1Id),
                TaskStatus.IN_PROGRESS
        );

        mockMvc.perform(post("/api/projects/999999/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkStatusEmptyTaskIdsReturns400() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(List.of(), TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @WithMockUser(username = "bulk_admin", roles = {"ADMIN"})
    public void testBulkStatusNullStatusReturns400() throws Exception {
        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"taskIds\": [" + task1Id + "], \"status\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @WithMockUser(username = "bulk_member", roles = {"MEMBER"})
    public void testMemberRoleDisallowedTransitionReportedInBulk() throws Exception {
        // MEMBER cannot jump from TODO directly to DONE
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(
                List.of(task1Id),
                TaskStatus.DONE,
                "Done attempt",
                BulkOperationMode.BEST_EFFORT
        );

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(1)))
                .andExpect(jsonPath("$.successCount", is(0)))
                .andExpect(jsonPath("$.failureCount", is(1)))
                .andExpect(jsonPath("$.results[0].success", is(false)))
                .andExpect(jsonPath("$.results[0].errorMessage", containsString("is not allowed for role MEMBER")));
    }

    @Test
    public void testUnauthenticatedCannotAccessBulkEndpoints() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(List.of(task1Id), TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/bulk/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}
