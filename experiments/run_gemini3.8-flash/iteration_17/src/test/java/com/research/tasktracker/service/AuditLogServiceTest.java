package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class AuditLogServiceTest {

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Test
    @WithMockUser(username = "audit_tester@example.com", roles = {"ADMIN"})
    public void testManualAuditLogCreationWithPrincipal() {
        AuditLog log = auditLogService.log("Project", 100L, "CREATE", "Manual audit log test");

        assertNotNull(log.getId());
        assertEquals("Project", log.getEntityName());
        assertEquals(100L, log.getEntityId());
        assertEquals("CREATE", log.getAction());
        assertEquals("audit_tester@example.com", log.getPrincipal());
        assertNotNull(log.getTimestamp());
    }

    @Test
    @WithMockUser(username = "admin_operator@example.com", roles = {"ADMIN"})
    public void testProjectLifecycleCreatesAuditRecords() {
        ProjectResponse created = projectService.createProject(new ProjectRequest("Audited Project", "Testing audit trails"));
        Long projectId = created.getId();

        List<AuditLogResponse> createLogs = auditLogService.getAuditLogsByEntity("Project", projectId);
        assertFalse(createLogs.isEmpty());
        assertEquals("CREATE", createLogs.get(0).getAction());
        assertEquals("admin_operator@example.com", createLogs.get(0).getPrincipal());

        projectService.updateProject(projectId, new ProjectRequest("Audited Project Updated", "Updated description"));
        List<AuditLogResponse> updateLogs = auditLogService.getAuditLogsByEntity("Project", projectId);
        assertEquals(2, updateLogs.size());
        assertEquals("UPDATE", updateLogs.get(0).getAction());

        projectService.deleteProject(projectId);
        List<AuditLogResponse> deleteLogs = auditLogService.getAuditLogsByEntity("Project", projectId);
        assertEquals(3, deleteLogs.size());
        assertEquals("DELETE", deleteLogs.get(0).getAction());
    }

    @Test
    @WithMockUser(username = "task_manager@example.com", roles = {"ADMIN"})
    public void testTaskLifecycleCreatesAuditRecords() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Task Audit Project", "Testing task audit trails"));
        Long projectId = project.getId();

        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Audited Task", "Initial", TaskStatus.TODO, null, null));
        Long taskId = task.getId();

        List<AuditLogResponse> taskLogs = auditLogService.getAuditLogsByEntity("Task", taskId);
        assertEquals(1, taskLogs.size());
        assertEquals("CREATE", taskLogs.get(0).getAction());
        assertEquals("task_manager@example.com", taskLogs.get(0).getPrincipal());

        taskService.assignTask(taskId, new AssignTaskRequest("assignee@example.com"));
        taskLogs = auditLogService.getAuditLogsByEntity("Task", taskId);
        assertEquals(2, taskLogs.size());
        assertEquals("ASSIGN", taskLogs.get(0).getAction());
        assertTrue(taskLogs.get(0).getDetails().contains("assignee@example.com"));

        taskService.updateTask(taskId, new TaskRequest("Audited Task", "Done", TaskStatus.DONE, null, "assignee@example.com"));
        taskLogs = auditLogService.getAuditLogsByEntity("Task", taskId);
        assertEquals(3, taskLogs.size());
        assertEquals("UPDATE", taskLogs.get(0).getAction());

        taskService.deleteTask(taskId);
        taskLogs = auditLogService.getAuditLogsByEntity("Task", taskId);
        assertEquals(4, taskLogs.size());
        assertEquals("DELETE", taskLogs.get(0).getAction());
    }

    @Test
    public void testGetAuditLogByIdNotFoundThrowsException() {
        assertThrows(ResourceNotFoundException.class, () -> auditLogService.getAuditLogById(999999L));
    }

    @Test
    public void testGetAuditLogsByEmptyEntityThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> auditLogService.getAuditLogsByEntity("", 1L));
        assertThrows(IllegalArgumentException.class, () -> auditLogService.getAuditLogsByEntity(null, 1L));
    }
}
