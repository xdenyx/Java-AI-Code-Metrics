package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class TaskSearchServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    private Long projectId;

    @BeforeEach
    public void setUp() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Service Search Project", "Testing TaskService search"));
        this.projectId = project.getId();

        taskService.createTask(projectId, new TaskRequest("Fix Security Vulnerability", "Upgrade vulnerable libraries", TaskStatus.TODO, LocalDate.of(2025, 2, 10), "sec@example.com"));
        taskService.createTask(projectId, new TaskRequest("Add Redis Cache", "Cache project responses", TaskStatus.IN_PROGRESS, LocalDate.of(2025, 3, 15), "cache@example.com"));
        taskService.createTask(projectId, new TaskRequest("Write Documentation", "Document REST endpoints", TaskStatus.DONE, LocalDate.of(2025, 4, 20), "doc@example.com"));
    }

    @Test
    public void testSearchByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<TaskResponse> results = taskService.searchTasks(projectId, TaskStatus.TODO, null, null, null, null, pageable);

        assertEquals(1, results.getTotalElements());
        assertEquals("Fix Security Vulnerability", results.getContent().get(0).getTitle());
    }

    @Test
    public void testSearchByKeyword() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<TaskResponse> results = taskService.searchTasks(projectId, null, null, null, "cache", null, pageable);

        assertEquals(1, results.getTotalElements());
        assertEquals("Add Redis Cache", results.getContent().get(0).getTitle());
    }

    @Test
    public void testSearchByDateRange() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<TaskResponse> results = taskService.searchTasks(
                projectId,
                null,
                LocalDate.of(2025, 2, 1),
                LocalDate.of(2025, 3, 31),
                null,
                null,
                pageable
        );

        assertEquals(2, results.getTotalElements());
    }

    @Test
    public void testInvalidDateRangeThrowsException() {
        Pageable pageable = PageRequest.of(0, 10);
        assertThrows(IllegalArgumentException.class, () -> {
            taskService.searchTasks(
                    projectId,
                    null,
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 1, 1),
                    null,
                    null,
                    pageable
            );
        });
    }

    @Test
    public void testNonExistentProjectIdThrowsResourceNotFoundException() {
        Pageable pageable = PageRequest.of(0, 10);
        assertThrows(ResourceNotFoundException.class, () -> {
            taskService.searchTasks(88888L, null, null, null, null, null, pageable);
        });
    }

    @Test
    public void testPaginationAndSorting() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by("dueDate").ascending());
        Page<TaskResponse> page = taskService.searchTasks(projectId, null, null, null, null, null, pageable);

        assertEquals(2, page.getContent().size());
        assertEquals(3, page.getTotalElements());
        assertEquals(2, page.getTotalPages());
        assertEquals("Fix Security Vulnerability", page.getContent().get(0).getTitle());
        assertEquals("Add Redis Cache", page.getContent().get(1).getTitle());
    }

    @Test
    public void testPaginationOutOfBoundsReturnsEmpty() {
        Pageable pageable = PageRequest.of(10, 2);
        Page<TaskResponse> page = taskService.searchTasks(projectId, null, null, null, null, null, pageable);

        assertTrue(page.getContent().isEmpty());
        assertEquals(3, page.getTotalElements());
        assertFalse(page.hasContent());
    }
}
