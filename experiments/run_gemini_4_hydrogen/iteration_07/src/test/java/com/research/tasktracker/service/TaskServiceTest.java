package com.research.tasktracker.service;

import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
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
import static org.mockito.Mockito.never;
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

    @Test
    void searchTasks_shouldReturnMappedPagedResponse() {
        Project project = new Project("Proj", "Desc");
        project.setId(10L);
        Task t1 = new Task(project, "Fix login", "JWT issue", TaskStatus.IN_PROGRESS, LocalDate.of(2025, 10, 20), "dev@team.com");
        t1.setId(1L);
        Task t2 = new Task(project, "Add tests", "Unit tests", TaskStatus.IN_PROGRESS, LocalDate.of(2025, 10, 22), "qa@team.com");
        t2.setId(2L);

        Pageable pageable = PageRequest.of(0, 2, Sort.by("dueDate").ascending());
        Page<Task> page = new PageImpl<>(Arrays.asList(t1, t2), pageable, 5);

        when(projectService.findProjectEntityById(10L)).thenReturn(project);
        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class))).thenReturn(page);

        PagedResponse<TaskResponse> result = taskService.searchTasks(
                10L,
                TaskStatus.IN_PROGRESS,
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2025, 10, 31),
                "login",
                null,
                pageable
        );

        assertEquals(2, result.getContent().size());
        assertEquals(0, result.getPage());
        assertEquals(2, result.getSize());
        assertEquals(5L, result.getTotalElements());
        assertEquals(3, result.getTotalPages());
        assertTrue(result.isFirst());
        assertFalse(result.isLast());
        assertEquals("Fix login", result.getContent().get(0).getTitle());
        verify(projectService).findProjectEntityById(10L);
        verify(taskRepository).findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class));
    }

    @Test
    void searchTasks_whenProjectNotFound_shouldThrowNotFound() {
        when(projectService.findProjectEntityById(999L))
                .thenThrow(new ResourceNotFoundException("Project not found with id: 999"));

        assertThrows(ResourceNotFoundException.class, () -> taskService.searchTasks(
                999L, null, null, null, null, null, PageRequest.of(0, 10)
        ));
        verify(taskRepository, never()).findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class));
    }

    @Test
    void searchTasks_whenDueDateFromAfterDueDateTo_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> taskService.searchTasks(
                null,
                null,
                LocalDate.of(2025, 11, 10),
                LocalDate.of(2025, 11, 1),
                null,
                null,
                PageRequest.of(0, 10)
        ));
        verify(taskRepository, never()).findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class));
    }

    @Test
    void searchTasks_whenPageSizeExceedsMax_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> taskService.searchTasks(
                null, null, null, null, null, null, PageRequest.of(0, 101)
        ));
        verify(taskRepository, never()).findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class));
    }

    @Test
    void searchTasks_whenInvalidSortField_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> taskService.searchTasks(
                null, null, null, null, null, null, PageRequest.of(0, 10, Sort.by("unknownField"))
        ));
        verify(taskRepository, never()).findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class));
    }

    @Test
    void searchTasks_whenNullPageable_shouldDefaultToPageZeroSizeTwenty() {
        Page<Task> emptyPage = new PageImpl<>(Collections.emptyList(), PageRequest.of(0, 20), 0);
        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class))).thenReturn(emptyPage);

        PagedResponse<TaskResponse> result = taskService.searchTasks(null, null, null, null, null, null, null);

        assertEquals(0, result.getPage());
        assertEquals(20, result.getSize());
        assertEquals(0L, result.getTotalElements());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());
    }
}
