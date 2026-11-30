package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    void createTaskStoresTaskWithDefaultStatus() {
        Project project = new Project("Alpha", "Alpha project");
        project.setId(1L);

        TaskRequest request = new TaskRequest("Write docs", "Document the API", null, LocalDate.of(2025, 1, 31));

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(10L);
            return toSave;
        });

        TaskResponse response = taskService.create(1L, request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("Write docs", response.getTitle());
        assertEquals(TaskStatus.TODO, response.getStatus());
        assertEquals(1L, response.getProjectId());
    }

    @Test
    void createTaskThrowsWhenProjectMissing() {
        TaskRequest request = new TaskRequest("Orphan task", null, TaskStatus.TODO, null);
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.create(99L, request));
    }

    @Test
    void assignTaskSetsAssigneeEmail() {
        Task task = new Task();
        task.setId(5L);
        task.setTitle("Review PR");
        task.setStatus(TaskStatus.IN_PROGRESS);

        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.assignTask(5L, "dev@example.com");

        assertEquals("dev@example.com", response.getAssigneeEmail());
        assertEquals("Review PR", response.getTitle());
    }

    @Test
    void assignTaskThrowsWhenTaskMissing() {
        when(taskRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.assignTask(42L, "dev@example.com"));
    }
}
