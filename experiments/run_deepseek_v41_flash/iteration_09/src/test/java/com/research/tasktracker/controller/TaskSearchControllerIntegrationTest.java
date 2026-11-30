package com.research.tasktracker.controller;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "searcher@example.com", roles = "MEMBER")
class TaskSearchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task saveTask(Project project, String title, String description, TaskStatus status, LocalDate dueDate) {
        Task task = new Task(project, title);
        task.setDescription(description);
        task.setStatus(status);
        task.setDueDate(dueDate);
        return taskRepository.save(task);
    }

    @Test
    void searchByStatusReturnsMatchingTasks() throws Exception {
        Project project = createProject("P1");
        saveTask(project, "Task A", "a desc", TaskStatus.TODO, null);
        saveTask(project, "Task B", "b desc", TaskStatus.DONE, null);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search").param("status", "DONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Task B"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchByKeywordMatchesTitle() throws Exception {
        Project project = createProject("P2");
        saveTask(project, "Fix login bug", "Some description", TaskStatus.TODO, null);
        saveTask(project, "Update docs", "Unrelated", TaskStatus.TODO, null);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search").param("keyword", "login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Fix login bug"));
    }

    @Test
    void searchByKeywordMatchesDescription() throws Exception {
        Project project = createProject("P3");
        saveTask(project, "Alpha", "contains needle inside description", TaskStatus.TODO, null);
        saveTask(project, "Beta", "nothing here", TaskStatus.TODO, null);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search").param("keyword", "needle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Alpha"));
    }

    @Test
    void searchByDueDateRangeFiltersResults() throws Exception {
        Project project = createProject("P4");
        saveTask(project, "Early", "in range", TaskStatus.TODO, LocalDate.of(2025, 1, 10));
        saveTask(project, "Mid", "in range", TaskStatus.TODO, LocalDate.of(2025, 6, 10));
        saveTask(project, "Before", "before range", TaskStatus.TODO, LocalDate.of(2024, 1, 10));
        saveTask(project, "After", "after range", TaskStatus.TODO, LocalDate.of(2026, 1, 10));
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search")
                        .param("dueDateFrom", "2025-01-01")
                        .param("dueDateTo", "2025-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void searchWithCombinedFilters() throws Exception {
        Project project = createProject("P5");
        saveTask(project, "Deploy alpha", "target", TaskStatus.DONE, LocalDate.of(2025, 2, 1));
        saveTask(project, "Deploy beta", "target", TaskStatus.TODO, LocalDate.of(2025, 2, 1));
        saveTask(project, "Review alpha", "target", TaskStatus.DONE, LocalDate.of(2025, 3, 1));
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search")
                        .param("status", "DONE")
                        .param("keyword", "deploy")
                        .param("dueDateFrom", "2025-01-01")
                        .param("dueDateTo", "2025-02-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Deploy alpha"));
    }

    @Test
    void searchPaginatesResults() throws Exception {
        Project project = createProject("P6");
        saveTask(project, "Task 1", "d", TaskStatus.TODO, null);
        saveTask(project, "Task 2", "d", TaskStatus.TODO, null);
        saveTask(project, "Task 3", "d", TaskStatus.TODO, null);
        saveTask(project, "Task 4", "d", TaskStatus.TODO, null);
        saveTask(project, "Task 5", "d", TaskStatus.TODO, null);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sortBy", "title")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void searchWithInvalidStatusReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("status", "NOT_A_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchWithNegativePageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchWithZeroSizeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchWithOversizedSizeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchWithInvalidDueDateRangeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search")
                        .param("dueDateFrom", "2025-12-31")
                        .param("dueDateTo", "2025-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchWithInvalidSortFieldReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tasks/search").param("sortBy", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithAnonymousUser
    void searchWithoutAuthenticationIsRejected() throws Exception {
        mockMvc.perform(get("/api/tasks/search"))
                .andExpect(status().isUnauthorized());
    }
}
