package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "auditor@example.com", roles = "ADMIN")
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
    private TaskRepository taskRepository;

    private Project createProjectDirectly(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    @Test
    void createProjectCreatesAuditRecord() throws Exception {
        ProjectRequest request = new ProjectRequest("Audited Project", "Audit me");

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        List<AuditLog> logs = auditLogRepository.findAll();
        assertEquals(1, logs.size());
        AuditLog log = logs.get(0);
        assertEquals("PROJECT", log.getEntityType());
        assertEquals(AuditAction.CREATE, log.getAction());
        assertEquals("auditor@example.com", log.getPrincipal());
        assertNotNull(log.getEntityId());
        assertNotNull(log.getTimestamp());
        assertTrue(log.getDetails().contains("Audited Project"));
    }

    @Test
    void updateProjectCreatesUpdateAuditRecord() throws Exception {
        Project project = createProjectDirectly("Before Update");
        ProjectRequest request = new ProjectRequest("After Update", "changed");

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(
                "PROJECT", project.getId());
        assertEquals(1, logs.size());
        assertEquals(AuditAction.UPDATE, logs.get(0).getAction());
        assertEquals("auditor@example.com", logs.get(0).getPrincipal());
    }

    @Test
    void deleteProjectCreatesDeleteAuditRecord() throws Exception {
        Project project = createProjectDirectly("To Delete");
        Long projectId = project.getId();

        mockMvc.perform(delete("/api/projects/" + projectId))
                .andExpect(status().isNoContent());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(
                "PROJECT", projectId);
        assertEquals(1, logs.size());
        assertEquals(AuditAction.DELETE, logs.get(0).getAction());
    }

    @Test
    void createTaskCreatesAuditRecord() throws Exception {
        Project project = createProjectDirectly("Task Project");
        TaskRequest request = new TaskRequest("Audited task", "desc", TaskStatus.TODO, null);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeOrderByTimestampDesc("TASK");
        assertEquals(1, logs.size());
        assertEquals(AuditAction.CREATE, logs.get(0).getAction());
        assertEquals("auditor@example.com", logs.get(0).getPrincipal());
    }

    @Test
    void updateTaskCreatesUpdateAuditRecord() throws Exception {
        Project project = createProjectDirectly("Task Update Project");
        Task task = taskRepository.save(new Task(project, "Original"));
        TaskRequest request = new TaskRequest("Renamed", "desc", TaskStatus.DONE, null);

        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(
                "TASK", task.getId());
        assertEquals(1, logs.size());
        assertEquals(AuditAction.UPDATE, logs.get(0).getAction());
    }

    @Test
    void assignTaskCreatesAssignAuditRecord() throws Exception {
        Project project = createProjectDirectly("Task Assign Project");
        Task task = taskRepository.save(new Task(project, "Assign me"));
        AssigneeRequest request = new AssigneeRequest("engineer@example.com");

        mockMvc.perform(put("/api/tasks/" + task.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(
                "TASK", task.getId());
        assertEquals(1, logs.size());
        assertEquals(AuditAction.ASSIGN, logs.get(0).getAction());
        assertTrue(logs.get(0).getDetails().contains("engineer@example.com"));
    }

    @Test
    void deleteTaskCreatesDeleteAuditRecord() throws Exception {
        Project project = createProjectDirectly("Task Delete Project");
        Task task = taskRepository.save(new Task(project, "Delete me"));
        Long taskId = task.getId();

        mockMvc.perform(delete("/api/tasks/" + taskId))
                .andExpect(status().isNoContent());

        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc("TASK", taskId);
        assertEquals(1, logs.size());
        assertEquals(AuditAction.DELETE, logs.get(0).getAction());
    }

    @Test
    void getAuditLogsAsAdminReturnsEntries() throws Exception {
        Project project = createProjectDirectly("Listed Project");
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Listed", "x"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].entityType").value("PROJECT"))
                .andExpect(jsonPath("$[0].action").value("CREATE"))
                .andExpect(jsonPath("$[0].principal").value("auditor@example.com"))
                .andExpect(jsonPath("$[0].timestamp").exists());

        assertNotNull(project.getId());
    }

    @Test
    void getAuditLogsFilteredByEntity() throws Exception {
        Project project = createProjectDirectly("Filter Project");
        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Filtered task", "d", TaskStatus.TODO, null))))
                .andExpect(status().isCreated());

        List<AuditLog> taskLogs = auditLogRepository.findByEntityTypeOrderByTimestampDesc("TASK");
        assertEquals(1, taskLogs.size());
        Long taskId = taskLogs.get(0).getEntityId();

        mockMvc.perform(get("/api/audit-logs")
                        .param("entityType", "TASK")
                        .param("entityId", String.valueOf(taskId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].entityId").value(taskId));
    }

    @Test
    void getAuditLogByIdReturnsEntry() throws Exception {
        createProjectDirectly("Single");
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Single", "x"))))
                .andExpect(status().isCreated());

        Long auditId = auditLogRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/audit-logs/" + auditId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(auditId))
                .andExpect(jsonPath("$.entityType").value("PROJECT"));
    }

    @Test
    void getUnknownAuditLogReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/audit-logs/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getAuditLogsWithInvalidEntityIdReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/audit-logs").param("entityId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void failedEntityMutationDoesNotCreateAuditRecord() throws Exception {
        mockMvc.perform(put("/api/projects/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Ghost", "nope"))))
                .andExpect(status().isNotFound());

        assertEquals(0, auditLogRepository.findAll().size());
    }
}
