package com.research.tasktracker.service;

import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.InvalidDeadlineShiftException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskPriorityAndOverdueServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createTask_shouldDefaultPriorityToMediumAndRespectExplicitPriority() {
        Project project = createProject(1L);
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task t = invocation.getArgument(0);
            t.setId(10L);
            return t;
        });

        TaskRequest defaultReq = new TaskRequest("Default Priority", "Desc", TaskStatus.TODO, null, LocalDate.now().plusDays(3), null);
        TaskResponse defaultResp = taskService.createTask(1L, defaultReq);
        assertEquals(TaskPriority.MEDIUM, defaultResp.getPriority());
        assertFalse(defaultResp.isOverdue());

        TaskRequest urgentReq = new TaskRequest("Urgent Task", "Desc", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().minusDays(1), null);
        TaskResponse urgentResp = taskService.createTask(1L, urgentReq);
        assertEquals(TaskPriority.URGENT, urgentResp.getPriority());
        assertTrue(urgentResp.isOverdue());
    }

    @Test
    void isTaskOverdue_shouldEvaluateReferenceDateAndStatusCorrectly() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);

        Task overdueTodo = new Task(project, "Overdue", null, TaskStatus.TODO, TaskPriority.HIGH, LocalDate.of(2026, 5, 9), null);
        Task overdueInProgress = new Task(project, "Overdue IP", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW, LocalDate.of(2026, 5, 1), null);
        Task pastButDone = new Task(project, "Done", null, TaskStatus.DONE, TaskPriority.URGENT, LocalDate.of(2026, 5, 1), null);
        Task dueToday = new Task(project, "Today", null, TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 5, 10), null);
        Task dueFuture = new Task(project, "Future", null, TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 5, 11), null);
        Task noDueDate = new Task(project, "No date", null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null);

        assertTrue(taskService.isTaskOverdue(overdueTodo, referenceDate));
        assertTrue(taskService.isTaskOverdue(overdueInProgress, referenceDate));
        assertFalse(taskService.isTaskOverdue(pastButDone, referenceDate));
        assertFalse(taskService.isTaskOverdue(dueToday, referenceDate));
        assertFalse(taskService.isTaskOverdue(dueFuture, referenceDate));
        assertFalse(taskService.isTaskOverdue(noDueDate, referenceDate));
        assertFalse(taskService.isTaskOverdue(null, referenceDate));
    }

    @Test
    void updateTaskPriority_shouldUpdateAndRecordAuditLog() {
        Project project = createProject(1L);
        Task task = new Task(project, "Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.of(2026, 6, 1), null);
        task.setId(5L);

        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse response = taskService.updateTaskPriority(5L, TaskPriority.HIGH);

        assertEquals(TaskPriority.HIGH, response.getPriority());
        verify(auditLogService).record(eq("Task"), eq(5L), eq(AuditAction.UPDATE), contains("HIGH"));
    }

    @Test
    void updateTaskPriority_whenNullOrMissingTask_shouldThrowExpectedException() {
        assertThrows(IllegalArgumentException.class, () -> taskService.updateTaskPriority(5L, null));

        when(taskRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> taskService.updateTaskPriority(999L, TaskPriority.URGENT));
    }

    @Test
    void shiftDeadline_whenExtendingOverdueTaskToFuture_shouldSucceedAndClearOverdue() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);
        Task task = new Task(project, "Overdue Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2026, 5, 5), null);
        task.setId(7L);

        when(taskRepository.findById(7L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse response = taskService.shiftDeadline(7L, LocalDate.of(2026, 5, 20), referenceDate);

        assertEquals(LocalDate.of(2026, 5, 20), response.getDueDate());
        assertFalse(response.isOverdue());
        verify(auditLogService).record(eq("Task"), eq(7L), eq(AuditAction.UPDATE), contains("2026-05-20"));
    }

    @Test
    void shiftDeadline_whenSettingDueDateOnUnscheduledTask_shouldSucceed() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);
        Task task = new Task(project, "Unscheduled", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null);
        task.setId(8L);

        when(taskRepository.findById(8L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse response = taskService.shiftDeadline(8L, referenceDate, referenceDate);

        assertEquals(referenceDate, response.getDueDate());
        assertFalse(response.isOverdue());
    }

    @Test
    void shiftDeadline_whenInvalidShifts_shouldThrowInvalidDeadlineShiftException() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);

        Task activeTask = new Task(project, "Active", null, TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 5, 20), null);
        activeTask.setId(11L);
        Task doneTask = new Task(project, "Done", null, TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.of(2026, 5, 20), null);
        doneTask.setId(12L);

        when(taskRepository.findById(11L)).thenReturn(Optional.of(activeTask));
        when(taskRepository.findById(12L)).thenReturn(Optional.of(doneTask));

        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.shiftDeadline(11L, null, referenceDate));
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.shiftDeadline(11L, LocalDate.of(2026, 5, 9), referenceDate));
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.shiftDeadline(11L, LocalDate.of(2026, 5, 15), referenceDate));
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.shiftDeadline(12L, LocalDate.of(2026, 5, 25), referenceDate));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTask_whenInvalidDeadlineShift_shouldThrowInvalidDeadlineShiftException() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);

        Task activeTask = new Task(project, "Active", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2026, 5, 20), null);
        activeTask.setId(21L);
        Task doneTask = new Task(project, "Done", null, TaskStatus.DONE, TaskPriority.HIGH, LocalDate.of(2026, 5, 20), null);
        doneTask.setId(22L);
        Task unscheduledTask = new Task(project, "Unscheduled", null, TaskStatus.TODO, TaskPriority.LOW, null, null);
        unscheduledTask.setId(23L);

        when(taskRepository.findById(21L)).thenReturn(Optional.of(activeTask));
        when(taskRepository.findById(22L)).thenReturn(Optional.of(doneTask));
        when(taskRepository.findById(23L)).thenReturn(Optional.of(unscheduledTask));

        TaskRequest earlierDeadlineReq = new TaskRequest("Active", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2026, 5, 15), null);
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.updateTask(21L, earlierDeadlineReq, referenceDate));

        TaskRequest removeDeadlineReq = new TaskRequest("Active", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, null);
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.updateTask(21L, removeDeadlineReq, referenceDate));

        TaskRequest shiftDoneReq = new TaskRequest("Done", null, TaskStatus.DONE, TaskPriority.HIGH, LocalDate.of(2026, 5, 25), null);
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.updateTask(22L, shiftDoneReq, referenceDate));

        TaskRequest pastFromNullReq = new TaskRequest("Unscheduled", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.of(2026, 5, 1), null);
        assertThrows(InvalidDeadlineShiftException.class, () -> taskService.updateTask(23L, pastFromNullReq, referenceDate));

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTask_whenDoneTaskKeepsSameDeadline_shouldAllowUpdatingOtherFields() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);
        Task doneTask = new Task(project, "Done", null, TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.of(2026, 5, 5), null);
        doneTask.setId(30L);

        when(taskRepository.findById(30L)).thenReturn(Optional.of(doneTask));
        when(taskRepository.save(doneTask)).thenReturn(doneTask);

        TaskRequest sameDeadlineReq = new TaskRequest("Done Updated", "Notes", TaskStatus.DONE, TaskPriority.URGENT, LocalDate.of(2026, 5, 5), null);
        TaskResponse response = taskService.updateTask(30L, sameDeadlineReq, referenceDate);

        assertEquals("Done Updated", response.getTitle());
        assertEquals(TaskPriority.URGENT, response.getPriority());
        assertFalse(response.isOverdue());
    }

    @Test
    void getOverdueTasks_shouldReturnFlaggedTasksForProject() {
        Project project = createProject(1L);
        LocalDate referenceDate = LocalDate.of(2026, 5, 10);
        Task t1 = new Task(project, "Late 1", null, TaskStatus.TODO, TaskPriority.URGENT, LocalDate.of(2026, 5, 2), null);
        t1.setId(1L);
        Task t2 = new Task(project, "Late 2", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2026, 5, 8), null);
        t2.setId(2L);

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Sort.class)))
                .thenReturn(Arrays.asList(t1, t2));

        List<TaskResponse> responses = taskService.getOverdueTasks(1L, referenceDate);

        assertEquals(2, responses.size());
        assertTrue(responses.get(0).isOverdue());
        assertEquals(TaskPriority.URGENT, responses.get(0).getPriority());
        assertTrue(responses.get(1).isOverdue());
    }

    @Test
    void searchTasks_withPriorityAndOverdueFiltersAndPrioritySort_shouldSucceed() {
        Project project = createProject(1L);
        Task urgentTask = new Task(project, "Urgent", null, TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().minusDays(2), null);
        urgentTask.setId(1L);
        Pageable pageable = PageRequest.of(0, 10, Sort.by("priority").descending());
        Page<Task> page = new PageImpl<>(Collections.singletonList(urgentTask), pageable, 1);

        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class))).thenReturn(page);

        PagedResponse<TaskResponse> result = taskService.searchTasks(
                null, null, TaskPriority.URGENT, true, null, null, null, null, pageable
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(TaskPriority.URGENT, result.getContent().get(0).getPriority());
        assertTrue(result.getContent().get(0).isOverdue());
    }

    private Project createProject(Long id) {
        Project project = new Project("Test Project", "Description");
        project.setId(id);
        return project;
    }
}
