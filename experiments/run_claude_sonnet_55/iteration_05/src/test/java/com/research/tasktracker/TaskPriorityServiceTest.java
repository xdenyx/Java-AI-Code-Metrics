package com.research.tasktracker;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskPriorityServiceTest {

    private TaskRepository repo;
    private ProjectService projectService;
    private TaskService service;
    private Project project;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(TaskRepository.class);
        projectService = Mockito.mock(ProjectService.class);
        AuditService audit = Mockito.mock(AuditService.class);
        service = new TaskService(repo, projectService, audit);
        project = new Project();
        project.setId(1L);
        Mockito.when(repo.save(Mockito.any(Task.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Task task(TaskStatus status, LocalDate due) {
        Task t = new Task();
        t.setId(5L);
        t.setProject(project);
        t.setTitle("T");
        t.setStatus(status);
        t.setDueDate(due);
        Mockito.when(repo.findById(5L)).thenReturn(Optional.of(t));
        return t;
    }

    private TaskRequest req(TaskStatus status, LocalDate due) {
        TaskRequest r = new TaskRequest();
        r.setTitle("T");
        r.setStatus(status);
        r.setDueDate(due);
        return r;
    }

    @Test
    void overdueRules() {
        LocalDate today = LocalDate.of(2030, 6, 1);
        assertTrue(service.isOverdue(task(TaskStatus.TODO, today.minusDays(1)), today));
        assertTrue(service.isOverdue(task(TaskStatus.IN_PROGRESS, today.minusDays(10)), today));
        assertFalse(service.isOverdue(task(TaskStatus.TODO, today), today));
        assertFalse(service.isOverdue(task(TaskStatus.TODO, today.plusDays(1)), today));
        assertFalse(service.isOverdue(task(TaskStatus.DONE, today.minusDays(1)), today));
        assertFalse(service.isOverdue(task(TaskStatus.TODO, null), today));
    }

    @Test
    void defaultPriorityIsMedium() {
        assertEquals(TaskPriority.MEDIUM, new Task().getPriority());
    }

    @Test
    void createAppliesPriority() {
        Mockito.when(projectService.getEntity(1L)).thenReturn(project);
        TaskRequest r = req(null, null);
        r.setPriority(TaskPriority.URGENT);
        TaskResponse res = service.create(1L, r);
        assertEquals(TaskPriority.URGENT, res.getPriority());
        assertFalse(res.isOverdue());
    }

    @Test
    void updateWithoutPriorityKeepsExisting() {
        Task t = task(TaskStatus.TODO, null);
        t.setPriority(TaskPriority.HIGH);
        TaskResponse res = service.update(5L, req(null, null));
        assertEquals(TaskPriority.HIGH, res.getPriority());
    }

    @Test
    void shiftingDueDateIntoPastIsRejected() {
        task(TaskStatus.TODO, LocalDate.now().plusDays(5));
        assertThrows(InvalidRequestException.class,
                () -> service.update(5L, req(null, LocalDate.now().minusDays(1))));
    }

    @Test
    void shiftingDueDateOfCompletedTaskIsRejected() {
        task(TaskStatus.DONE, LocalDate.now().plusDays(5));
        assertThrows(InvalidRequestException.class,
                () -> service.update(5L, req(null, LocalDate.now().plusDays(9))));
    }

    @Test
    void shiftingForwardIsAllowed() {
        task(TaskStatus.TODO, LocalDate.now().plusDays(5));
        LocalDate newDate = LocalDate.now().plusDays(9);
        assertEquals(newDate, service.update(5L, req(null, newDate)).getDueDate());
    }

    @Test
    void unchangedPastDueDateIsAllowedAndOverdueFlagged() {
        LocalDate past = LocalDate.now().minusDays(3);
        task(TaskStatus.TODO, past);
        TaskResponse res = service.update(5L, req(null, past));
        assertTrue(res.isOverdue());
    }

    @Test
    void completingTaskWithPastDueDateUnchangedIsAllowed() {
        LocalDate past = LocalDate.now().minusDays(3);
        task(TaskStatus.TODO, past);
        TaskResponse res = service.update(5L, req(TaskStatus.DONE, past));
        assertFalse(res.isOverdue());
    }
}
