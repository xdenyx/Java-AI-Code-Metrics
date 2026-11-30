package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkLogServiceTest {

    @Mock
    private WorkLogRepository workLogRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private WorkLogService workLogService;

    @Test
    void testCalculateTaskAndProjectHours() {
        Project project = new Project("Project X", "Desc");

        Task task1 = new Task();
        task1.setId(1L);
        task1.setEstimatedHours(10.0);
        task1.setProject(project);

        Task task2 = new Task();
        task2.setId(2L);
        task2.setEstimatedHours(15.0);
        task2.setProject(project);

        project.getTasks().add(task1);
        project.getTasks().add(task2);

        WorkLog log1 = new WorkLog(task1, "user@research.com", 4.0, LocalDate.now(), "Work 1");
        WorkLog log2 = new WorkLog(task1, "user@research.com", 3.0, LocalDate.now(), "Work 2");
        task1.getWorkLogs().add(log1);
        task1.getWorkLogs().add(log2);

        WorkLog log3 = new WorkLog(task2, "user@research.com", 12.0, LocalDate.now(), "Work 3");
        task2.getWorkLogs().add(log3);

        assertEquals(7.0, task1.getTotalLoggedHours(), 0.001);
        assertEquals(12.0, task2.getTotalLoggedHours(), 0.001);

        assertEquals(25.0, project.getTotalEstimatedHours(), 0.001);
        assertEquals(19.0, project.getTotalLoggedHours(), 0.001);
    }

    @Test
    void testAddWorkLogNegativeHoursThrows() {
        assertThrows(IllegalArgumentException.class, () -> {
            workLogService.addWorkLog(1L, -2.5, LocalDate.now(), "Invalid");
        });
    }

    @Test
    void testUpdateWorkLogUnauthorizedForbidden() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("other@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_MEMBER"))
        );

        WorkLog existing = new WorkLog();
        existing.setId(10L);
        existing.setAuthorEmail("owner@research.com");
        existing.setHoursSpent(5.0);

        when(workLogRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(SecurityException.class, () -> {
            workLogService.updateWorkLog(10L, 6.0, LocalDate.now(), "Updated");
        });

        verify(workLogRepository, never()).save(any(WorkLog.class));

        SecurityContextHolder.clearContext();
    }
}
