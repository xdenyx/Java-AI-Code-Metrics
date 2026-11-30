package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createTask_shouldDefaultStatusToTodoWhenNull() {
        Project project = new Project("Proj", "Desc");
        project.setId(10L);
        TaskRequest request = new TaskRequest("Task 1", "Details", null, LocalDate.of(2025, 12, 31), null);
        Task saved = new Task(project, "Task 1", "Details", TaskStatus.TODO, LocalDate.of(2025, 12, 31), null);
        saved.setId(5L);

        when(projectService.findProjectEntityById(10L)).thenReturn(project);
        when(taskRepository.save(any(Task.class))).thenReturn(saved);

        TaskResponse response = taskService.createTask(10L, request);

        assertEquals(5L, response.getId());
        assertEquals(10L, response.getProjectId());
        assertEquals(TaskStatus.TODO, response.getStatus());
    }

    @Test
    void assignTask_shouldUpdateAssigneeEmail() {
        Project project = new Project("Proj", "Desc");
        project.setId(10L);
        Task task = new Task(project, "Task 1", "Details", TaskStatus.IN_PROGRESS, null, null);
        task.setId(5L);

        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse response = taskService.assignTask(5L, "dev@example.com");

        assertEquals("dev@example.com", response.getAssigneeEmail());
        verify(taskRepository).save(task);
    }

    @Test
    void getTaskById_whenMissing_shouldThrowNotFound() {
        when(taskRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.getTaskById(404L));
    }
}
