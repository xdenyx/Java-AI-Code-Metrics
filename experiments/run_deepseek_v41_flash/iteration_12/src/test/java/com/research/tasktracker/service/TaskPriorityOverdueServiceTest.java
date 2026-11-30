package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskPriorityOverdueServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createTaskDefaultsPriorityToMedium() {
        Project project = new Project("Alpha", "desc");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(20L);
            return toSave;
        });

        TaskRequest request = new TaskRequest("Write docs", "doc", TaskStatus.TODO, null);
        TaskResponse response = taskService.create(1L, request);

        assertEquals(TaskPriority.MEDIUM, response.getPriority());
        assertFalse(response.isOverdue());
    }

    @Test
    void createTaskUsesProvidedPriority() {
        Project project = new Project("Alpha", "desc");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(21L);
            return toSave;
        });

        TaskRequest request = new TaskRequest("Hotfix", "urgent work", TaskStatus.TODO,
                TaskPriority.URGENT, LocalDate.now().plusDays(2));
        TaskResponse response = taskService.create(1L, request);

        assertEquals(TaskPriority.URGENT, response.getPriority());
        assertFalse(response.isOverdue());
    }

    @Test
    void createTaskFlagsPastDueDateAsOverdue() {
        Project project = new Project("Alpha", "desc");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(22L);
            return toSave;
        });

        TaskRequest request = new TaskRequest("Late", "late work", TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH, LocalDate.now().minusDays(3));
        TaskResponse response = taskService.create(1L, request);

        assertTrue(response.isOverdue());
    }

    @Test
    void createTaskThrowsWhenProjectMissing() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());
        TaskRequest request = new TaskRequest("Orphan", null, TaskStatus.TODO, TaskPriority.LOW, null);

        assertThrows(ResourceNotFoundException.class, () -> taskService.create(99L, request));
    }

    @Test
    void updateTaskChangesPriority() {
        Task task = new Task();
        task.setId(5L);
        task.setTitle("Review PR");
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setPriority(TaskPriority.LOW);
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskRequest request = new TaskRequest("Review PR", "desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null);
        TaskResponse response = taskService.update(5L, request);

        assertEquals(TaskPriority.HIGH, response.getPriority());
    }

    @Test
    void updateTaskKeepsPriorityWhenRequestOmitsIt() {
        Task task = new Task();
        task.setId(6L);
        task.setTitle("Keep");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.URGENT);
        when(taskRepository.findById(6L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskRequest request = new TaskRequest("Keep", "desc", TaskStatus.TODO, null);
        TaskResponse response = taskService.update(6L, request);

        assertEquals(TaskPriority.URGENT, response.getPriority());
    }

    @Test
    void updateTaskRejectsDeadlineShiftIntoThePast() {
        Task task = new Task();
        task.setId(7L);
        task.setTitle("Shift");
        task.setStatus(TaskStatus.TODO);
        task.setDueDate(LocalDate.now().plusDays(10));
        when(taskRepository.findById(7L)).thenReturn(Optional.of(task));

        TaskRequest request = new TaskRequest("Shift", "desc", TaskStatus.TODO, null,
                LocalDate.now().minusDays(1));

        assertThrows(IllegalArgumentException.class, () -> taskService.update(7L, request));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTaskAllowsDeadlineShiftIntoTheFuture() {
        Task task = new Task();
        task.setId(8L);
        task.setTitle("Shift");
        task.setStatus(TaskStatus.TODO);
        task.setDueDate(LocalDate.now().plusDays(2));
        when(taskRepository.findById(8L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDate newDate = LocalDate.now().plusDays(20);
        TaskRequest request = new TaskRequest("Shift", "desc", TaskStatus.TODO, null, newDate);
        TaskResponse response = taskService.update(8L, request);

        assertEquals(newDate, response.getDueDate());
        assertFalse(response.isOverdue());
    }

    @Test
    void updateTaskRejectsDeadlineChangeOnCompletedTask() {
        Task task = new Task();
        task.setId(9L);
        task.setTitle("Done");
        task.setStatus(TaskStatus.DONE);
        task.setDueDate(LocalDate.now().plusDays(5));
        when(taskRepository.findById(9L)).thenReturn(Optional.of(task));

        TaskRequest request = new TaskRequest("Done", "desc", TaskStatus.DONE, null,
                LocalDate.now().plusDays(30));

        assertThrows(IllegalArgumentException.class, () -> taskService.update(9L, request));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTaskAllowsUnchangedDueDateOnCompletedTask() {
        LocalDate dueDate = LocalDate.now().plusDays(5);
        Task task = new Task();
        task.setId(10L);
        task.setTitle("Done");
        task.setStatus(TaskStatus.DONE);
        task.setDueDate(dueDate);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskRequest request = new TaskRequest("Done", "desc", TaskStatus.DONE, null, dueDate);
        TaskResponse response = taskService.update(10L, request);

        assertEquals(dueDate, response.getDueDate());
        assertFalse(response.isOverdue());
    }

    @Test
    void findOverdueTasksReturnsMappedResponses() {
        Task overdueTask = new Task();
        overdueTask.setId(11L);
        overdueTask.setTitle("Late task");
        overdueTask.setStatus(TaskStatus.IN_PROGRESS);
        overdueTask.setPriority(TaskPriority.HIGH);
        overdueTask.setDueDate(LocalDate.now().minusDays(2));

        when(taskRepository.findByDueDateBeforeAndStatusNot(any(LocalDate.class), eq(TaskStatus.DONE)))
                .thenReturn(List.of(overdueTask));

        List<TaskResponse> responses = taskService.findOverdueTasks();

        assertEquals(1, responses.size());
        assertTrue(responses.get(0).isOverdue());
        assertEquals(TaskPriority.HIGH, responses.get(0).getPriority());
    }

    @Test
    void completedTaskIsNeverFlaggedOverdue() {
        Task done = new Task();
        done.setId(12L);
        done.setTitle("Finished");
        done.setStatus(TaskStatus.DONE);
        done.setDueDate(LocalDate.now().minusDays(30));

        assertFalse(com.research.tasktracker.mapper.DtoMapper.toTaskResponse(done).isOverdue());
    }

    @Test
    void taskWithoutDueDateIsNeverFlaggedOverdue() {
        Task task = new Task();
        task.setId(13L);
        task.setTitle("No deadline");
        task.setStatus(TaskStatus.TODO);

        assertFalse(com.research.tasktracker.mapper.DtoMapper.toTaskResponse(task).isOverdue());
    }
}
