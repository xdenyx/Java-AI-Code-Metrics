package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.model.BulkMode;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "bulk-user@example.com", roles = "MEMBER")
class BulkOperationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private LabelRepository labelRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title, TaskStatus status) {
        Task task = new Task(project, title);
        task.setStatus(status);
        return taskRepository.save(task);
    }

    private Label createLabel(Project project, String name) {
        Label label = new Label();
        label.setProject(project);
        label.setName(name);
        label.setColor("#00FF00");
        return labelRepository.save(label);
    }

    @Test
    void bulkStatusBestEffortReturnsPerItemReport() throws Exception {
        Project project = createProject("Bulk Status");
        Task valid = createTask(project, "Valid", TaskStatus.TODO);
        Task invalid = createTask(project, "Invalid", TaskStatus.BACKLOG);

        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Arrays.asList(valid.getId(), invalid.getId()));
        request.setStatus(TaskStatus.IN_PROGRESS);
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("BEST_EFFORT"))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[0].success").value(true))
                .andExpect(jsonPath("$.results[0].taskId").value(valid.getId()))
                .andExpect(jsonPath("$.results[1].success").value(false))
                .andExpect(jsonPath("$.results[1].taskId").value(invalid.getId()))
                .andExpect(jsonPath("$.results[1].errorCode").value("VALIDATION_ERROR"));

        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(valid.getId()).orElseThrow().getStatus());
        assertEquals(TaskStatus.BACKLOG, taskRepository.findById(invalid.getId()).orElseThrow().getStatus());
    }

    @Test
    void bulkStatusBestEffortAllSucceed() throws Exception {
        Project project = createProject("Bulk Status All");
        Task t1 = createTask(project, "A", TaskStatus.TODO);
        Task t2 = createTask(project, "B", TaskStatus.TODO);

        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Arrays.asList(t1.getId(), t2.getId()));
        request.setStatus(TaskStatus.IN_PROGRESS);
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(2))
                .andExpect(jsonPath("$.failureCount").value(0));

        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(t1.getId()).orElseThrow().getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(t2.getId()).orElseThrow().getStatus());
    }

    @Test
    void bulkStatusReportsAllInvalidItemsWhenAllFail() throws Exception {
        Project project = createProject("Bulk Invalid All");
        Task t1 = createTask(project, "A", TaskStatus.BACKLOG);
        Task t2 = createTask(project, "B", TaskStatus.BACKLOG);

        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Arrays.asList(t1.getId(), t2.getId()));
        request.setStatus(TaskStatus.DONE);
        request.setResolutionComment("done");
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(0))
                .andExpect(jsonPath("$.failureCount").value(2))
                .andExpect(jsonPath("$.results[0].errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void bulkStatusTransactionalAllSucceed() throws Exception {
        Project project = createProject("Bulk Tx");
        Task t1 = createTask(project, "A", TaskStatus.TODO);
        Task t2 = createTask(project, "B", TaskStatus.TODO);

        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Arrays.asList(t1.getId(), t2.getId()));
        request.setStatus(TaskStatus.IN_PROGRESS);
        request.setMode(BulkMode.TRANSACTIONAL);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("TRANSACTIONAL"))
                .andExpect(jsonPath("$.successCount").value(2));

        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(t1.getId()).orElseThrow().getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskRepository.findById(t2.getId()).orElseThrow().getStatus());
    }

    @Test
    void bulkStatusWithEmptyTaskIdsReturnsBadRequest() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(new ArrayList<>());
        request.setStatus(TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void bulkStatusWithMissingTargetReturnsBadRequest() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Collections.singletonList(1L));

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void bulkReassignBestEffortReportsNotFound() throws Exception {
        Project project = createProject("Bulk Reassign");
        Task t1 = createTask(project, "A", TaskStatus.TODO);

        BulkReassignRequest request = new BulkReassignRequest();
        request.setTaskIds(Arrays.asList(t1.getId(), 999999L));
        request.setAssigneeEmail("new-owner@example.com");
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[1].errorCode").value("NOT_FOUND"));

        assertEquals("new-owner@example.com",
                taskRepository.findById(t1.getId()).orElseThrow().getAssigneeEmail());
    }

    @Test
    void bulkReassignWithInvalidEmailReturnsBadRequest() throws Exception {
        BulkReassignRequest request = new BulkReassignRequest();
        request.setTaskIds(Collections.singletonList(1L));
        request.setAssigneeEmail("not-an-email");

        mockMvc.perform(post("/api/tasks/bulk/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void bulkApplyLabelBestEffortPartialCrossProjectFailure() throws Exception {
        Project projectA = createProject("Bulk Label A");
        Project projectB = createProject("Bulk Label B");
        Task taskA = createTask(projectA, "A", TaskStatus.TODO);
        Task taskB = createTask(projectB, "B", TaskStatus.TODO);
        Label labelA = createLabel(projectA, "Label A");

        BulkLabelRequest request = new BulkLabelRequest();
        request.setTaskIds(Arrays.asList(taskA.getId(), taskB.getId()));
        request.setLabelId(labelA.getId());
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[1].errorCode").value("VALIDATION_ERROR"));

        assertEquals(1, taskRepository.findById(taskA.getId()).orElseThrow().getLabels().size());
        assertEquals(0, taskRepository.findById(taskB.getId()).orElseThrow().getLabels().size());
    }

    @Test
    void bulkApplyLabelReportsMissingLabel() throws Exception {
        Project project = createProject("Bulk Label Missing");
        Task t1 = createTask(project, "A", TaskStatus.TODO);

        BulkLabelRequest request = new BulkLabelRequest();
        request.setTaskIds(Collections.singletonList(t1.getId()));
        request.setLabelId(999999L);
        request.setMode(BulkMode.BEST_EFFORT);

        mockMvc.perform(post("/api/tasks/bulk/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[0].errorCode").value("NOT_FOUND"));
    }

    @Test
    void bulkApplyLabelWithMissingLabelIdReturnsBadRequest() throws Exception {
        BulkLabelRequest request = new BulkLabelRequest();
        request.setTaskIds(Collections.singletonList(1L));

        mockMvc.perform(post("/api/tasks/bulk/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithAnonymousUser
    void bulkOperationsRequireAuthentication() throws Exception {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(Collections.singletonList(1L));
        request.setStatus(TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}
