package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkLogServiceTest {

    @Mock
    private WorkLogRepository workLogRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    private WorkLogService workLogService;

    private Project project;
    private Task task1;
    private Task task2;
    private Task task3;
    private User alice;

    @BeforeEach
    void setUp() {
        workLogService = new WorkLogService(
                workLogRepository,
                taskRepository,
                projectService,
                userRepository,
                auditLogService
        );
        project = new Project("Time Tracker", "Track hours");
        project.setId(1L);

        task1 = new Task(project, "Backend API", "Endpoints", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2026, 7, 10), "alice@team.com");
        task1.setId(10L);
        task1.setEstimatedHours(8.0);

        task2 = new Task(project, "Write Tests", "Unit + Integration", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 7, 12), "bob@team.com");
        task2.setId(20L);
        task2.setEstimatedHours(4.0);

        task3 = new Task(project, "Unestimated Task", "Ad-hoc", TaskStatus.DONE, TaskPriority.LOW, null, null);
        task3.setId(30L);

        alice = new User("Alice", "alice@team.com", "pw", Role.MEMBER);
        alice.setId(100L);
    }

    @Test
    void addWorkLog_whenValid_shouldSaveResolveAuthorAndRecordAudit() {
        LocalDate referenceDate = LocalDate.of(2026, 6, 15);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task1));
        when(userRepository.findByEmailIgnoreCase("alice@team.com")).thenReturn(Optional.of(alice));
        when(workLogRepository.save(any(WorkLog.class))).thenAnswer(inv -> {
            WorkLog wl = inv.getArgument(0);
            wl.setId(50L);
            wl.setCreatedAt(LocalDateTime.now());
            wl.setUpdatedAt(LocalDateTime.now());
            return wl;
        });

        WorkLogResponse response = workLogService.addWorkLog(
                10L,
                new WorkLogRequest(2.5, LocalDate.of(2026, 6, 14), "Implemented endpoints"),
                "alice@team.com",
                referenceDate
        );

        assertNotNull(response);
        assertEquals(50L, response.getId());
        assertEquals(10L, response.getTaskId());
        assertEquals(1L, response.getProjectId());
        assertEquals("alice@team.com", response.getAuthorEmail());
        assertEquals("Alice", response.getAuthorName());
        assertEquals(2.5, response.getSpentHours());
        assertEquals(LocalDate.of(2026, 6, 14), response.getWorkDate());
        assertEquals("Implemented endpoints", response.getDescription());
        verify(auditLogService).record(eq("WorkLog"), eq(50L), eq(AuditAction.CREATE), contains("2.5h"));
    }

    @Test
    void addWorkLog_whenInvalidInputs_shouldThrowIllegalArgumentException() {
        LocalDate referenceDate = LocalDate.of(2026, 6, 15);

        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(0.0, referenceDate, "Zero hours"), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(-1.5, referenceDate, "Negative hours"), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(Double.NaN, referenceDate, "NaN hours"), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(2.0, referenceDate.plusDays(1), "Future date"), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(2.0, null, "Missing date"), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(2.0, referenceDate, "   "), "alice@team.com", referenceDate));
        assertThrows(IllegalArgumentException.class, () -> workLogService.addWorkLog(
                10L, new WorkLogRequest(2.0, referenceDate, "Valid"), " ", referenceDate));

        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void updateAndDeleteWorkLog_shouldEnforceAuthorAndAdminPermissions() {
        LocalDate referenceDate = LocalDate.of(2026, 6, 15);
        WorkLog existing = new WorkLog(task1, "alice@team.com", "Alice", 2.0, LocalDate.of(2026, 6, 14), "Initial");
        existing.setId(77L);
        existing.setCreatedAt(LocalDateTime.now().minusHours(2));
        existing.setUpdatedAt(LocalDateTime.now().minusHours(2));

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task1));
        when(workLogRepository.findByIdAndTaskId(77L, 10L)).thenReturn(Optional.of(existing));
        when(workLogRepository.save(existing)).thenReturn(existing);

        assertThrows(AccessDeniedException.class, () -> workLogService.updateWorkLog(
                10L, 77L, new WorkLogRequest(3.0, referenceDate, "Tamper"), "bob@team.com", referenceDate));

        WorkLogResponse updated = workLogService.updateWorkLog(
                10L, 77L, new WorkLogRequest(3.5, referenceDate, "Updated note"), "ALICE@TEAM.COM", referenceDate);
        assertEquals(3.5, updated.getSpentHours());
        assertEquals("Updated note", updated.getDescription());
        verify(auditLogService).record(eq("WorkLog"), eq(77L), eq(AuditAction.UPDATE), contains("2.0 -> 3.5"));

        assertThrows(AccessDeniedException.class, () -> workLogService.deleteWorkLog(10L, 77L, "bob@team.com", false));
        verify(workLogRepository, never()).delete(any(WorkLog.class));

        workLogService.deleteWorkLog(10L, 77L, "admin@team.com", true);
        verify(workLogRepository).delete(existing);
        verify(auditLogService).record(eq("WorkLog"), eq(77L), eq(AuditAction.DELETE), contains("workLog id=77"));
    }

    @Test
    void getWorkLogsByTaskId_withDateFilter_shouldFilterInclusivelyAndValidateRange() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task1));
        WorkLog wl1 = new WorkLog(task1, "alice@team.com", "Alice", 1.5, LocalDate.of(2026, 6, 10), "Day 1");
        wl1.setId(1L);
        WorkLog wl2 = new WorkLog(task1, "alice@team.com", "Alice", 2.0, LocalDate.of(2026, 6, 12), "Day 2");
        wl2.setId(2L);
        WorkLog wl3 = new WorkLog(task1, "alice@team.com", "Alice", 3.0, LocalDate.of(2026, 6, 15), "Day 3");
        wl3.setId(3L);
        when(workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(10L)).thenReturn(Arrays.asList(wl3, wl2, wl1));

        List<WorkLogResponse> filtered = workLogService.getWorkLogsByTaskId(
                10L, LocalDate.of(2026, 6, 11), LocalDate.of(2026, 6, 14));
        assertEquals(1, filtered.size());
        assertEquals(2L, filtered.get(0).getId());

        assertThrows(IllegalArgumentException.class, () -> workLogService.getWorkLogsByTaskId(
                10L, LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 10)));
    }

    @Test
    void getTaskTimeSummary_shouldCalculateExactTotalsUnderOverAndWithoutEstimate() {
        WorkLog wl1 = new WorkLog(task1, "alice@team.com", "Alice", 0.1, LocalDate.of(2026, 6, 10), "Part 1");
        WorkLog wl2 = new WorkLog(task1, "bob@team.com", "Bob", 0.2, LocalDate.of(2026, 6, 11), "Part 2");
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task1));
        when(workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(10L)).thenReturn(Arrays.asList(wl2, wl1));

        TaskTimeSummaryResponse underSummary = workLogService.getTaskTimeSummary(10L);
        assertEquals(8.0, underSummary.getEstimatedHours());
        assertEquals(0.3, underSummary.getTotalLoggedHours());
        assertEquals(7.7, underSummary.getRemainingHours());
        assertEquals(-7.7, underSummary.getVarianceHours());
        assertFalse(underSummary.isOverEstimate());
        assertEquals(2, underSummary.getWorkLogCount());

        WorkLog wl3 = new WorkLog(task2, "bob@team.com", "Bob", 5.5, LocalDate.of(2026, 6, 12), "Overtime");
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task2));
        when(workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(20L)).thenReturn(Collections.singletonList(wl3));

        TaskTimeSummaryResponse overSummary = workLogService.getTaskTimeSummary(20L);
        assertEquals(4.0, overSummary.getEstimatedHours());
        assertEquals(5.5, overSummary.getTotalLoggedHours());
        assertEquals(0.0, overSummary.getRemainingHours());
        assertEquals(1.5, overSummary.getVarianceHours());
        assertTrue(overSummary.isOverEstimate());

        WorkLog wl4 = new WorkLog(task3, "alice@team.com", "Alice", 2.0, LocalDate.of(2026, 6, 12), "No estimate");
        when(taskRepository.findById(30L)).thenReturn(Optional.of(task3));
        when(workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(30L)).thenReturn(Collections.singletonList(wl4));

        TaskTimeSummaryResponse noEstimateSummary = workLogService.getTaskTimeSummary(30L);
        assertNull(noEstimateSummary.getEstimatedHours());
        assertEquals(2.0, noEstimateSummary.getTotalLoggedHours());
        assertNull(noEstimateSummary.getRemainingHours());
        assertNull(noEstimateSummary.getVarianceHours());
        assertFalse(noEstimateSummary.isOverEstimate());
    }

    @Test
    void getProjectTimeSummary_shouldAggregateEstimatesAndLoggedHoursAcrossAllTasks() {
        WorkLog wl1 = new WorkLog(task1, "alice@team.com", "Alice", 6.5, LocalDate.of(2026, 6, 10), "API");
        WorkLog wl2 = new WorkLog(task2, "bob@team.com", "Bob", 5.0, LocalDate.of(2026, 6, 11), "Tests");
        WorkLog wl3 = new WorkLog(task3, "alice@team.com", "Alice", 2.5, LocalDate.of(2026, 6, 12), "Ad-hoc");

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(task2, task1, task3));
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(1L)).thenReturn(Arrays.asList(wl3, wl2, wl1));

        ProjectTimeSummaryResponse summary = workLogService.getProjectTimeSummary(1L);

        assertEquals(1L, summary.getProjectId());
        assertEquals("Time Tracker", summary.getProjectName());
        assertEquals(3, summary.getTotalTasks());
        assertEquals(2, summary.getTasksWithEstimate());
        assertEquals(12.0, summary.getTotalEstimatedHours());
        assertEquals(14.0, summary.getTotalLoggedHours());
        assertEquals(0.0, summary.getRemainingHours());
        assertEquals(2.0, summary.getVarianceHours());
        assertTrue(summary.isOverEstimate());
        assertEquals(3, summary.getTotalWorkLogCount());
        assertEquals(3, summary.getTaskSummaries().size());
        assertEquals(10L, summary.getTaskSummaries().get(0).getTaskId());
        assertEquals(20L, summary.getTaskSummaries().get(1).getTaskId());
        assertEquals(30L, summary.getTaskSummaries().get(2).getTaskId());
    }

    @Test
    void missingTaskOrWorkLog_shouldThrowResourceNotFoundException() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> workLogService.getTaskTimeSummary(999L));

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task1));
        when(workLogRepository.findByIdAndTaskId(888L, 10L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> workLogService.getWorkLogById(10L, 888L));
    }
}
