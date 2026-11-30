package com.research.tasktracker.service;

import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
    private ProjectRepository projectRepository;

    @InjectMocks
    private WorkLogService workLogService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String email, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authority)));
    }

    private Task task(Long id, String title) {
        Task task = new Task();
        task.setId(id);
        task.setTitle(title);
        return task;
    }

    @Test
    void createStoresWorkLogForCurrentUser() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Task task = task(1L, "Task A");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(workLogRepository.save(any(WorkLog.class))).thenAnswer(invocation -> {
            WorkLog w = invocation.getArgument(0);
            w.setId(100L);
            return w;
        });

        WorkLogResponse response = workLogService.create(1L,
                new WorkLogRequest(LocalDate.now(), 2.5, "did stuff"));

        assertEquals(100L, response.getId());
        assertEquals(1L, response.getTaskId());
        assertEquals("dev@example.com", response.getAuthorEmail());
        assertEquals(2.5, response.getHours());
        assertEquals("did stuff", response.getDescription());
    }

    @Test
    void createWithoutAuthenticationThrowsForbidden() {
        assertThrows(ForbiddenOperationException.class,
                () -> workLogService.create(1L, new WorkLogRequest(LocalDate.now(), 1.0, "x")));
        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void createThrowsWhenTaskMissing() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> workLogService.create(99L, new WorkLogRequest(LocalDate.now(), 1.0, "x")));
    }

    @Test
    void createRejectsNonPositiveHours() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        when(taskRepository.findById(2L)).thenReturn(Optional.of(task(2L, "Task B")));

        assertThrows(IllegalArgumentException.class,
                () -> workLogService.create(2L, new WorkLogRequest(LocalDate.now(), 0.0, "x")));
        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void createRejectsHoursOverLimit() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        when(taskRepository.findById(3L)).thenReturn(Optional.of(task(3L, "Task C")));

        assertThrows(IllegalArgumentException.class,
                () -> workLogService.create(3L, new WorkLogRequest(LocalDate.now(), 25.0, "x")));
        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void createRejectsFutureDate() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        when(taskRepository.findById(4L)).thenReturn(Optional.of(task(4L, "Task D")));

        assertThrows(IllegalArgumentException.class,
                () -> workLogService.create(4L, new WorkLogRequest(LocalDate.now().plusDays(1), 1.0, "x")));
        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(workLogRepository.findById(50L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> workLogService.findById(50L));
    }

    @Test
    void updateByAuthorSucceeds() {
        authenticate("author@example.com", "ROLE_MEMBER");
        WorkLog workLog = new WorkLog();
        workLog.setId(60L);
        workLog.setAuthorEmail("author@example.com");
        workLog.setTask(task(5L, "Task E"));
        workLog.setHours(1.0);
        when(workLogRepository.findById(60L)).thenReturn(Optional.of(workLog));
        when(workLogRepository.save(any(WorkLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkLogResponse response = workLogService.update(60L,
                new WorkLogRequest(LocalDate.now(), 3.0, "updated"));

        assertEquals(3.0, response.getHours());
        assertEquals("updated", response.getDescription());
    }

    @Test
    void updateByOtherUserThrowsForbidden() {
        authenticate("other@example.com", "ROLE_MEMBER");
        WorkLog workLog = new WorkLog();
        workLog.setId(61L);
        workLog.setAuthorEmail("author@example.com");
        when(workLogRepository.findById(61L)).thenReturn(Optional.of(workLog));

        assertThrows(ForbiddenOperationException.class,
                () -> workLogService.update(61L, new WorkLogRequest(LocalDate.now(), 1.0, "x")));
        verify(workLogRepository, never()).save(any(WorkLog.class));
    }

    @Test
    void updateByAdminSucceeds() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        WorkLog workLog = new WorkLog();
        workLog.setId(62L);
        workLog.setAuthorEmail("author@example.com");
        workLog.setTask(task(6L, "Task F"));
        when(workLogRepository.findById(62L)).thenReturn(Optional.of(workLog));
        when(workLogRepository.save(any(WorkLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkLogResponse response = workLogService.update(62L,
                new WorkLogRequest(LocalDate.now(), 4.0, "admin edit"));

        assertEquals(4.0, response.getHours());
    }

    @Test
    void deleteByAuthorSucceeds() {
        authenticate("author@example.com", "ROLE_MEMBER");
        WorkLog workLog = new WorkLog();
        workLog.setId(70L);
        workLog.setAuthorEmail("author@example.com");
        when(workLogRepository.findById(70L)).thenReturn(Optional.of(workLog));

        workLogService.delete(70L);

        verify(workLogRepository).delete(workLog);
    }

    @Test
    void deleteByOtherUserThrowsForbidden() {
        authenticate("other@example.com", "ROLE_MEMBER");
        WorkLog workLog = new WorkLog();
        workLog.setId(71L);
        workLog.setAuthorEmail("author@example.com");
        when(workLogRepository.findById(71L)).thenReturn(Optional.of(workLog));

        assertThrows(ForbiddenOperationException.class, () -> workLogService.delete(71L));
        verify(workLogRepository, never()).delete(any(WorkLog.class));
    }

    @Test
    void deleteByAdminSucceeds() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        WorkLog workLog = new WorkLog();
        workLog.setId(72L);
        workLog.setAuthorEmail("author@example.com");
        when(workLogRepository.findById(72L)).thenReturn(Optional.of(workLog));

        workLogService.delete(72L);

        verify(workLogRepository).delete(workLog);
    }

    @Test
    void findByTaskReturnsMappedList() {
        when(taskRepository.findById(80L)).thenReturn(Optional.of(task(80L, "Task G")));
        WorkLog workLog = new WorkLog();
        workLog.setId(81L);
        workLog.setAuthorEmail("a@example.com");
        workLog.setHours(2.0);
        workLog.setLoggedDate(LocalDate.now());
        workLog.setTask(task(80L, "Task G"));
        when(workLogRepository.findByTaskIdOrderByLoggedDateDescIdDesc(80L))
                .thenReturn(List.of(workLog));

        List<WorkLogResponse> responses = workLogService.findByTask(80L);

        assertEquals(1, responses.size());
        assertEquals(81L, responses.get(0).getId());
    }

    @Test
    void findByTaskUnknownThrows() {
        when(taskRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> workLogService.findByTask(404L));
    }

    @Test
    void taskSummaryComputesTotals() {
        Task task = task(90L, "Task H");
        task.setEstimatedHours(8.0);
        when(taskRepository.findById(90L)).thenReturn(Optional.of(task));
        when(workLogRepository.sumHoursByTaskId(90L)).thenReturn(5.0);

        TimeSummaryResponse summary = workLogService.taskSummary(90L);

        assertEquals(90L, summary.getTaskId());
        assertEquals(8.0, summary.getEstimatedHours());
        assertEquals(5.0, summary.getTotalLoggedHours());
        assertEquals(3.0, summary.getRemainingHours());
        assertFalse(summary.isOverEstimate());
    }

    @Test
    void taskSummaryFlagsOverEstimate() {
        Task task = task(91L, "Task I");
        task.setEstimatedHours(4.0);
        when(taskRepository.findById(91L)).thenReturn(Optional.of(task));
        when(workLogRepository.sumHoursByTaskId(91L)).thenReturn(6.0);

        TimeSummaryResponse summary = workLogService.taskSummary(91L);

        assertEquals(-2.0, summary.getRemainingHours());
        assertTrue(summary.isOverEstimate());
    }

    @Test
    void taskSummaryHandlesNoEstimateAndNoLogs() {
        Task task = task(92L, "Task J");
        when(taskRepository.findById(92L)).thenReturn(Optional.of(task));
        when(workLogRepository.sumHoursByTaskId(92L)).thenReturn(null);

        TimeSummaryResponse summary = workLogService.taskSummary(92L);

        assertEquals(0.0, summary.getEstimatedHours());
        assertEquals(0.0, summary.getTotalLoggedHours());
        assertFalse(summary.isOverEstimate());
    }

    @Test
    void taskSummaryUnknownThrows() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> workLogService.taskSummary(999L));
    }

    @Test
    void projectSummaryAggregatesAcrossTasks() {
        Project project = new Project("Alpha", "desc");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        Task t1 = task(100L, "T1");
        t1.setEstimatedHours(5.0);
        Task t2 = task(101L, "T2");
        t2.setEstimatedHours(3.0);
        Task t3 = task(102L, "T3");
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(t1, t2, t3));
        when(workLogRepository.sumHoursByProjectId(1L)).thenReturn(6.0);

        TimeSummaryResponse summary = workLogService.projectSummary(1L);

        assertEquals(1L, summary.getProjectId());
        assertEquals(8.0, summary.getEstimatedHours());
        assertEquals(6.0, summary.getTotalLoggedHours());
        assertEquals(2.0, summary.getRemainingHours());
        assertFalse(summary.isOverEstimate());
    }

    @Test
    void projectSummaryUnknownThrows() {
        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> workLogService.projectSummary(999L));
    }
}
