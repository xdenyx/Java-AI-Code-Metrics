package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.InvalidSprintStateException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private AuditLogService auditLogService;

    private SprintService sprintService;
    private TaskService taskService;

    private Project project1;
    private Project project2;

    @BeforeEach
    void setUp() {
        sprintService = new SprintService(sprintRepository, projectService, taskRepository, auditLogService);
        taskService = new TaskService(taskRepository, projectService, auditLogService, null, sprintRepository);

        project1 = new Project("Project Alpha", "Main");
        project1.setId(1L);
        project2 = new Project("Project Beta", "Secondary");
        project2.setId(2L);
    }

    @Test
    void createSprint_whenValid_shouldSaveAsPlannedAndRecordAudit() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project1);
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> {
            Sprint s = inv.getArgument(0);
            s.setId(10L);
            s.setCreatedAt(LocalDateTime.now());
            return s;
        });

        SprintRequest request = new SprintRequest(
                "Sprint 1",
                "Deliver core auth",
                LocalDate.of(2026, 7, 1),
                LocalDate.of(2026, 7, 14)
        );
        SprintResponse response = sprintService.createSprint(1L, request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals("Sprint 1", response.getName());
        assertEquals(SprintStatus.PLANNED, response.getStatus());
        assertEquals(0, response.getTotalTasks());
        verify(auditLogService).record(eq("Sprint"), eq(10L), eq(AuditAction.CREATE), contains("Sprint 1"));
    }

    @Test
    void createSprint_whenEndDateBeforeStartDate_shouldThrowInvalidSprintStateException() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project1);

        SprintRequest badDates = new SprintRequest(
                "Invalid Sprint",
                "Bad dates",
                LocalDate.of(2026, 7, 15),
                LocalDate.of(2026, 7, 10)
        );

        assertThrows(InvalidSprintStateException.class, () -> sprintService.createSprint(1L, badDates));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void startSprint_whenPlannedAndNoOtherActive_shouldActivateSprint() {
        Sprint sprint = new Sprint(project1, "Sprint 1", "Goal", SprintStatus.PLANNED, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        sprint.setId(10L);

        when(sprintRepository.findById(10L)).thenReturn(Optional.of(sprint));
        when(sprintRepository.existsByProjectIdAndStatusAndIdNot(1L, SprintStatus.ACTIVE, 10L)).thenReturn(false);
        when(sprintRepository.save(sprint)).thenReturn(sprint);

        SprintResponse response = sprintService.startSprint(10L);

        assertEquals(SprintStatus.ACTIVE, response.getStatus());
        verify(auditLogService).record(eq("Sprint"), eq(10L), eq(AuditAction.UPDATE), contains("Started sprint"));
    }

    @Test
    void startSprint_whenAnotherActiveExistsInSameProject_shouldThrowInvalidSprintStateException() {
        Sprint planned = new Sprint(project1, "Sprint 2", "Goal", SprintStatus.PLANNED, LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 28));
        planned.setId(20L);

        when(sprintRepository.findById(20L)).thenReturn(Optional.of(planned));
        when(sprintRepository.existsByProjectIdAndStatusAndIdNot(1L, SprintStatus.ACTIVE, 20L)).thenReturn(true);

        assertThrows(InvalidSprintStateException.class, () -> sprintService.startSprint(20L));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void startSprint_whenAlreadyActiveOrCompleted_shouldThrowInvalidSprintStateException() {
        Sprint active = new Sprint(project1, "Active", null, SprintStatus.ACTIVE, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        active.setId(11L);
        Sprint completed = new Sprint(project1, "Done", null, SprintStatus.COMPLETED, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 14));
        completed.setId(12L);

        when(sprintRepository.findById(11L)).thenReturn(Optional.of(active));
        when(sprintRepository.findById(12L)).thenReturn(Optional.of(completed));

        assertThrows(InvalidSprintStateException.class, () -> sprintService.startSprint(11L));
        assertThrows(InvalidSprintStateException.class, () -> sprintService.startSprint(12L));
    }

    @Test
    void completeSprint_shouldMoveUnfinishedTasksToBacklogAndKeepDoneTasks() {
        Sprint sprint = new Sprint(project1, "Sprint 1", "Ship v1", SprintStatus.ACTIVE, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        sprint.setId(10L);

        Task doneTask = new Task(project1, "Done Task", null, TaskStatus.DONE, TaskPriority.HIGH, null, null);
        doneTask.setId(101L);
        doneTask.setSprint(sprint);

        Task todoTask = new Task(project1, "Todo Task", null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null);
        todoTask.setId(102L);
        todoTask.setSprint(sprint);

        Task inProgressTask = new Task(project1, "WIP Task", null, TaskStatus.IN_PROGRESS, TaskPriority.URGENT, null, null);
        inProgressTask.setId(103L);
        inProgressTask.setSprint(sprint);

        sprint.getTasks().addAll(Arrays.asList(doneTask, todoTask, inProgressTask));

        when(sprintRepository.findById(10L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findBySprintIdOrderByIdAsc(10L)).thenReturn(Arrays.asList(doneTask, todoTask, inProgressTask));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sprintRepository.save(sprint)).thenReturn(sprint);

        SprintResponse response = sprintService.completeSprint(10L);

        assertEquals(SprintStatus.COMPLETED, response.getStatus());
        assertNotNull(response.getCompletedAt());
        assertEquals(1, response.getTotalTasks());
        assertEquals(1, response.getCompletedTasks());
        assertEquals(Collections.singletonList(101L), response.getTaskIds());
        assertEquals(Arrays.asList(102L, 103L), response.getMovedToBacklogTaskIds());
        assertEquals(sprint, doneTask.getSprint());
        assertNull(todoTask.getSprint());
        assertNull(inProgressTask.getSprint());
        verify(auditLogService).record(eq("Sprint"), eq(10L), eq(AuditAction.UPDATE), contains("moved 2 unfinished task(s) to backlog"));
    }

    @Test
    void completeSprint_whenPlannedOrCompleted_shouldThrowInvalidSprintStateException() {
        Sprint planned = new Sprint(project1, "Planned", null, SprintStatus.PLANNED, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        planned.setId(15L);
        when(sprintRepository.findById(15L)).thenReturn(Optional.of(planned));

        assertThrows(InvalidSprintStateException.class, () -> sprintService.completeSprint(15L));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void updateSprint_whenCompleted_shouldThrowInvalidSprintStateException() {
        Sprint completed = new Sprint(project1, "Completed", null, SprintStatus.COMPLETED, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 14));
        completed.setId(16L);
        when(sprintRepository.findById(16L)).thenReturn(Optional.of(completed));

        SprintRequest req = new SprintRequest("Renamed", "Goal", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 14));
        assertThrows(InvalidSprintStateException.class, () -> sprintService.updateSprint(16L, req));
    }

    @Test
    void deleteSprint_shouldDetachTasksToBacklogAndDelete() {
        Sprint sprint = new Sprint(project1, "Temp Sprint", null, SprintStatus.PLANNED, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        sprint.setId(30L);
        Task task = new Task(project1, "Assigned Task", null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null);
        task.setId(200L);
        task.setSprint(sprint);
        sprint.getTasks().add(task);

        when(sprintRepository.findById(30L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findBySprintIdOrderByIdAsc(30L)).thenReturn(Collections.singletonList(task));

        sprintService.deleteSprint(30L);

        assertNull(task.getSprint());
        verify(taskRepository).save(task);
        verify(sprintRepository).delete(sprint);
        verify(auditLogService).record(eq("Sprint"), eq(30L), eq(AuditAction.DELETE), contains("Temp Sprint"));
    }

    @Test
    void assignTaskToSprint_shouldValidateSameProjectAndNonCompletedSprint() {
        Sprint activeSprintProj1 = new Sprint(project1, "Active 1", null, SprintStatus.ACTIVE, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        activeSprintProj1.setId(10L);
        Sprint completedSprintProj1 = new Sprint(project1, "Done 1", null, SprintStatus.COMPLETED, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 14));
        completedSprintProj1.setId(11L);
        Sprint sprintProj2 = new Sprint(project2, "Other Proj", null, SprintStatus.PLANNED, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 14));
        sprintProj2.setId(12L);

        Task task = new Task(project1, "Feature", null, TaskStatus.TODO, TaskPriority.HIGH, null, null);
        task.setId(50L);

        when(taskRepository.findById(50L)).thenReturn(Optional.of(task));
        when(sprintRepository.findById(10L)).thenReturn(Optional.of(activeSprintProj1));
        when(sprintRepository.findById(11L)).thenReturn(Optional.of(completedSprintProj1));
        when(sprintRepository.findById(12L)).thenReturn(Optional.of(sprintProj2));
        when(sprintRepository.findById(999L)).thenReturn(Optional.empty());
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse assigned = taskService.assignTaskToSprint(50L, 10L);
        assertEquals(10L, assigned.getSprintId());
        assertEquals("Active 1", assigned.getSprintName());

        TaskResponse movedToBacklog = taskService.assignTaskToSprint(50L, null);
        assertNull(movedToBacklog.getSprintId());
        assertNull(movedToBacklog.getSprintName());

        assertThrows(InvalidSprintStateException.class, () -> taskService.assignTaskToSprint(50L, 11L));
        assertThrows(IllegalArgumentException.class, () -> taskService.assignTaskToSprint(50L, 12L));
        assertThrows(ResourceNotFoundException.class, () -> taskService.assignTaskToSprint(50L, 999L));
    }
}