package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class WorkLogServiceTest {

    @Autowired
    private WorkLogService workLogService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AuthService authService;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Time Tracking Project", "For testing work logs"));
        this.projectId = project.getId();

        TaskRequest taskReq = new TaskRequest(
                "Feature Implementation",
                "Implement core features",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                LocalDate.now().plusDays(5),
                "dev@example.com",
                null,
                null,
                8.0
        );
        TaskResponse task = taskService.createTask(projectId, taskReq);
        this.taskId = task.getId();

        try {
            authService.register(new RegisterRequest("work_alice", "alice_work@corp.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("work_bob", "bob_work@corp.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testCreateWorkLogSuccess() {
        WorkLogRequest req = new WorkLogRequest(3.5, LocalDate.now(), "Developed API controllers");
        WorkLogResponse res = workLogService.createWorkLog(taskId, req);

        assertNotNull(res.getId());
        assertEquals(taskId, res.getTaskId());
        assertEquals(3.5, res.getHoursSpent());
        assertEquals(LocalDate.now(), res.getWorkDate());
        assertEquals("Developed API controllers", res.getDescription());
        assertEquals("work_alice", res.getUserUsername());
        assertEquals("alice_work@corp.com", res.getUserEmail());

        List<WorkLogResponse> logs = workLogService.getWorkLogsByTaskId(taskId);
        assertEquals(1, logs.size());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testTaskAndProjectTimeSummaryCalculations() {
        workLogService.createWorkLog(taskId, new WorkLogRequest(2.5, LocalDate.now().minusDays(1), "Phase 1"));
        workLogService.createWorkLog(taskId, new WorkLogRequest(3.0, LocalDate.now(), "Phase 2"));

        TaskTimeSummaryResponse taskSummary = workLogService.getTaskTimeSummary(taskId);
        assertEquals(taskId, taskSummary.getTaskId());
        assertEquals(8.0, taskSummary.getEstimatedHours());
        assertEquals(5.5, taskSummary.getTotalLoggedHours());
        assertEquals(2.5, taskSummary.getRemainingHours());
        assertEquals(2, taskSummary.getWorkLogCount());

        TaskRequest t2Req = new TaskRequest("Second Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null, null, null, 4.0);
        TaskResponse t2 = taskService.createTask(projectId, t2Req);
        workLogService.createWorkLog(t2.getId(), new WorkLogRequest(1.25, LocalDate.now(), "Setup"));

        ProjectTimeSummaryResponse projSummary = workLogService.getProjectTimeSummary(projectId);
        assertEquals(projectId, projSummary.getProjectId());
        assertEquals(12.0, projSummary.getTotalEstimatedHours());
        assertEquals(6.75, projSummary.getTotalLoggedHours());
        assertEquals(5.25, projSummary.getRemainingHours());
        assertEquals(2, projSummary.getTaskSummaries().size());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testOverLoggedHoursResultsInZeroRemainingHours() {
        workLogService.createWorkLog(taskId, new WorkLogRequest(10.0, LocalDate.now(), "Overtime work"));

        TaskTimeSummaryResponse taskSummary = workLogService.getTaskTimeSummary(taskId);
        assertEquals(8.0, taskSummary.getEstimatedHours());
        assertEquals(10.0, taskSummary.getTotalLoggedHours());
        assertEquals(0.0, taskSummary.getRemainingHours());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testLogWorkWithFutureDateThrowsIllegalArgumentException() {
        WorkLogRequest req = new WorkLogRequest(2.0, LocalDate.now().plusDays(1), "Future work");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            workLogService.createWorkLog(taskId, req);
        });
        assertEquals("Cannot log work for a future date", ex.getMessage());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testLogWorkWithZeroOrNegativeHoursThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> {
            workLogService.createWorkLog(taskId, new WorkLogRequest(0.0, LocalDate.now(), "Zero"));
        });
        assertThrows(IllegalArgumentException.class, () -> {
            workLogService.createWorkLog(taskId, new WorkLogRequest(-1.5, LocalDate.now(), "Negative"));
        });
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testLogWorkExceedingMaxHoursThrowsIllegalArgumentException() {
        WorkLogRequest req = new WorkLogRequest(25.0, LocalDate.now(), "Too much");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            workLogService.createWorkLog(taskId, req);
        });
        assertEquals("Hours spent cannot exceed 24 hours per log", ex.getMessage());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testUpdateWorkLogByAuthorSucceeds() {
        WorkLogResponse created = workLogService.createWorkLog(taskId, new WorkLogRequest(2.0, LocalDate.now(), "Initial entry"));

        WorkLogResponse updated = workLogService.updateWorkLog(taskId, created.getId(), new WorkLogRequest(4.0, LocalDate.now().minusDays(1), "Updated entry"));
        assertEquals(4.0, updated.getHoursSpent());
        assertEquals(LocalDate.now().minusDays(1), updated.getWorkDate());
        assertEquals("Updated entry", updated.getDescription());
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testUpdateWorkLogByDifferentMemberThrowsAccessDenied() {
        WorkLogResponse created = workLogService.createWorkLog(taskId, new WorkLogRequest(2.0, LocalDate.now(), "Alice entry"));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("work_bob", "password", List.of(new SimpleGrantedAuthority("ROLE_MEMBER")))
        );

        assertThrows(AccessDeniedException.class, () -> {
            workLogService.updateWorkLog(taskId, created.getId(), new WorkLogRequest(3.0, LocalDate.now(), "Bob modifying"));
        });
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testUpdateAndWorkLogByAdminSucceeds() {
        WorkLogResponse created = workLogService.createWorkLog(taskId, new WorkLogRequest(2.0, LocalDate.now(), "Alice entry"));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
        );

        WorkLogResponse updated = workLogService.updateWorkLog(taskId, created.getId(), new WorkLogRequest(5.0, LocalDate.now(), "Admin adjusted"));
        assertEquals(5.0, updated.getHoursSpent());

        workLogService.deleteWorkLog(taskId, created.getId());
        assertThrows(ResourceNotFoundException.class, () -> workLogService.getWorkLogById(taskId, created.getId()));
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testDeleteWorkLogByAuthorSucceeds() {
        WorkLogResponse created = workLogService.createWorkLog(taskId, new WorkLogRequest(1.5, LocalDate.now(), "Delete me"));
        workLogService.deleteWorkLog(taskId, created.getId());

        assertThrows(ResourceNotFoundException.class, () -> workLogService.getWorkLogById(taskId, created.getId()));
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testDeleteWorkLogByDifferentMemberThrowsAccessDenied() {
        WorkLogResponse created = workLogService.createWorkLog(taskId, new WorkLogRequest(1.5, LocalDate.now(), "Alice entry"));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("work_bob", "password", List.of(new SimpleGrantedAuthority("ROLE_MEMBER")))
        );

        assertThrows(AccessDeniedException.class, () -> {
            workLogService.deleteWorkLog(taskId, created.getId());
        });
    }

    @Test
    @WithMockUser(username = "work_alice", roles = {"MEMBER"})
    public void testDeleteTaskCleansUpWorkLogs() {
        workLogService.createWorkLog(taskId, new WorkLogRequest(3.0, LocalDate.now(), "Task work"));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
        );
        taskService.deleteTask(taskId);

        assertThrows(ResourceNotFoundException.class, () -> workLogService.getWorkLogsByTaskId(taskId));
    }
}
