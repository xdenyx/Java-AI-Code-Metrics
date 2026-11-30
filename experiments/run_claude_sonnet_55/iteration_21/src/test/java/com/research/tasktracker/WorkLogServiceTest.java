package com.research.tasktracker;

import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.WorkLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkLogServiceTest {

    private WorkLogRepository logs;
    private TaskRepository tasks;
    private ProjectService projects;
    private AuditService audit;
    private WorkLogService service;
    private Task task;

    @BeforeEach
    void setUp() {
        logs = Mockito.mock(WorkLogRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        projects = Mockito.mock(ProjectService.class);
        audit = Mockito.mock(AuditService.class);
        service = new WorkLogService(logs, tasks, projects, audit);
        Project p = new Project();
        p.setId(1L);
        task = new Task();
        task.setId(3L);
        task.setProject(p);
        Mockito.when(tasks.findById(3L)).thenReturn(Optional.of(task));
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        Mockito.when(logs.save(Mockito.any(WorkLog.class))).thenAnswer(inv -> {
            WorkLog w = inv.getArgument(0);
            if (w.getId() == null) {
                w.setId(10L);
            }
            return w;
        });
    }

    private WorkLogRequest req(Double hours, LocalDate date) {
        WorkLogRequest r = new WorkLogRequest();
        r.setHours(hours);
        r.setWorkDate(date);
        r.setDescription(" work ");
        return r;
    }

    private WorkLog existing(String author) {
        WorkLog w = new WorkLog();
        w.setId(10L);
        w.setTask(task);
        w.setAuthor(author);
        w.setHours(1);
        w.setWorkDate(LocalDate.now());
        Mockito.when(logs.findById(10L)).thenReturn(Optional.of(w));
        return w;
    }

    @Test
    void createStoresAuthorAndTrimmedDescription() {
        WorkLogResponse r = service.create(3L, req(1.5, LocalDate.now()));
        assertEquals("alice", r.getAuthor());
        assertEquals(1.5, r.getHours());
        assertEquals("work", r.getDescription());
    }

    @Test
    void createRejectsBadHoursAndFutureDate() {
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req(0.0, LocalDate.now())));
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req(24.5, LocalDate.now())));
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req(null, LocalDate.now())));
        assertThrows(InvalidRequestException.class,
                () -> service.create(3L, req(1.0, LocalDate.now().plusDays(1))));
    }

    @Test
    void createOnMissingTaskIsNotFound() {
        Mockito.when(tasks.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(9L, req(1.0, LocalDate.now())));
    }

    @Test
    void updateByNonAuthorIsForbidden() {
        existing("zed");
        assertThrows(ForbiddenOperationException.class,
                () -> service.update(10L, req(2.0, LocalDate.now())));
        assertThrows(ForbiddenOperationException.class, () -> service.delete(10L));
    }

    @Test
    void authorCanUpdateAndDelete() {
        WorkLog w = existing("alice");
        assertEquals(2.0, service.update(10L, req(2.0, LocalDate.now())).getHours());
        service.delete(10L);
        Mockito.verify(logs).delete(w);
    }

    @Test
    void taskSummaryWithEstimate() {
        task.setEstimatedHours(10.0);
        Mockito.when(logs.sumHoursByTask(3L)).thenReturn(4.25);
        TimeSummaryResponse s = service.taskSummary(3L);
        assertEquals(4.25, s.getLoggedHours());
        assertEquals(5.75, s.getRemainingHours());
        assertFalse(s.isOverBudget());
    }

    @Test
    void taskSummaryOverBudgetAndNoEstimate() {
        Mockito.when(logs.sumHoursByTask(3L)).thenReturn(null);
        TimeSummaryResponse none = service.taskSummary(3L);
        assertEquals(0.0, none.getLoggedHours());
        assertNull(none.getEstimatedHours());
        assertNull(none.getRemainingHours());
        task.setEstimatedHours(2.0);
        Mockito.when(logs.sumHoursByTask(3L)).thenReturn(3.0);
        TimeSummaryResponse over = service.taskSummary(3L);
        assertTrue(over.isOverBudget());
        assertEquals(-1.0, over.getRemainingHours());
    }

    @Test
    void projectSummaryAggregates() {
        Mockito.when(logs.sumHoursByProject(1L)).thenReturn(5.0);
        Mockito.when(tasks.sumEstimatedHoursByProject(1L)).thenReturn(8.0);
        TimeSummaryResponse s = service.projectSummary(1L);
        assertEquals(8.0, s.getEstimatedHours());
        assertEquals(3.0, s.getRemainingHours());
        assertFalse(s.isOverBudget());
    }

    @Test
    void setEstimateValidates() {
        assertThrows(InvalidRequestException.class, () -> service.setEstimate(3L, -1.0));
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        assertEquals(6.0, service.setEstimate(3L, 6.0).getEstimatedHours());
    }
}
