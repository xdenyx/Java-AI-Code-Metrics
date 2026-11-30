package com.research.tasktracker.service;

import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskSearchCriteria;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskSearchServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private TaskService taskService;

    private Task lastSavedTask = null;
    private Page<Task> lastPage = null;

    private Page<Task> pageOf(Task task) {
        return new PageImpl<>(List.of(task), PageRequest.of(0, 20), 1);
    }

    @Test
    void searchWithStatusReturnsPagedResult() {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("A task");
        task.setStatus(TaskStatus.TODO);
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pageOf(task));

        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setStatus(TaskStatus.TODO);

        PageResponse<TaskResponse> result = taskService.search(criteria);

        assertEquals(1, result.getContent().size());
        assertEquals(0, result.getPage());
        assertEquals(20, result.getSize());
        assertEquals(1L, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());
        assertEquals("A task", result.getContent().get(0).getTitle());
    }

    @Test
    void searchWithoutFiltersUsesPlainFindAll() {
        Task task = new Task();
        task.setId(5L);
        task.setTitle("All");
        task.setStatus(TaskStatus.DONE);
        when(taskRepository.findAll(any(Pageable.class))).thenReturn(pageOf(task));

        TaskSearchCriteria criteria = new TaskSearchCriteria();

        PageResponse<TaskResponse> result = taskService.search(criteria);

        assertEquals(1, result.getContent().size());
        assertEquals(5L, result.getContent().get(0).getId());
    }

    @Test
    void searchWithKeywordBuildsSpecification() {
        Task task = new Task();
        task.setId(2L);
        task.setTitle("Fix bug");
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pageOf(task));

        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setKeyword("fix");

        PageResponse<TaskResponse> result = taskService.search(criteria);

        assertEquals(1, result.getContent().size());
        assertEquals("Fix bug", result.getContent().get(0).getTitle());
    }

    @Test
    void searchWithDueDateRangeBuildsSpecification() {
        Task task = new Task();
        task.setId(3L);
        task.setTitle("Dated");
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pageOf(task));

        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setDueDateFrom(LocalDate.of(2025, 1, 1));
        criteria.setDueDateTo(LocalDate.of(2025, 12, 31));

        PageResponse<TaskResponse> result = taskService.search(criteria);

        assertEquals(1, result.getContent().size());
    }

    @Test
    void searchWithNegativePageThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setPage(-1);

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }

    @Test
    void searchWithZeroSizeThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setSize(0);

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }

    @Test
    void searchWithOversizedPageThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setSize(101);

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }

    @Test
    void searchWithInvalidDueDateRangeThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setDueDateFrom(LocalDate.of(2025, 12, 31));
        criteria.setDueDateTo(LocalDate.of(2025, 1, 1));

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }

    @Test
    void searchWithInvalidSortFieldThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setSortBy("bogus");

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }

    @Test
    void searchWithInvalidSortDirThrows() {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setSortDir("sideways");

        assertThrows(IllegalArgumentException.class, () -> taskService.search(criteria));
    }
}
