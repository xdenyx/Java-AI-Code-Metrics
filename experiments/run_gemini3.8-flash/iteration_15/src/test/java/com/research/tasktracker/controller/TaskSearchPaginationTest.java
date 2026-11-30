package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class TaskSearchPaginationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Searchable Project", "Project for testing search and pagination");
        String projectResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(projectResponse, "$.id");
        this.projectId = idNumber.longValue();

        createTask("Spring Boot Authentication", "Implement OAuth2 and JWT tokens", TaskStatus.TODO, LocalDate.of(2025, 3, 1), "alice@example.com");
        createTask("Database Migration", "Write Flyway scripts for user schema", TaskStatus.IN_PROGRESS, LocalDate.of(2025, 4, 15), "bob@example.com");
        createTask("Front-end Dashboard", "Build UI components using React", TaskStatus.DONE, LocalDate.of(2025, 5, 20), "charlie@example.com");
        createTask("Bugfix Login", "Fix session timeout issue during authentication", TaskStatus.TODO, LocalDate.of(2025, 6, 10), "alice@example.com");
        createTask("Unit Testing", "Write unit tests for task tracker services", TaskStatus.IN_PROGRESS, LocalDate.of(2025, 7, 5), "bob@example.com");
    }

    private void createTask(String title, String description, TaskStatus status, LocalDate dueDate, String assigneeEmail) throws Exception {
        TaskRequest request = new TaskRequest(title, description, status, dueDate, assigneeEmail);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    public void testSearchByStatus() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("status", "TODO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("TODO"))));
    }

    @Test
    public void testSearchByKeywordInTitle() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("keyword", "Dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Front-end Dashboard")));
    }

    @Test
    public void testSearchByKeywordInDescriptionCaseInsensitive() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("keyword", "flyway"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Database Migration")));
    }

    @Test
    public void testSearchByKeywordAcrossTitleAndDescription() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("keyword", "authentication"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));
    }

    @Test
    public void testSearchByDueDateRange() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("dueDateFrom", "2025-04-01")
                .param("dueDateTo", "2025-05-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));
    }

    @Test
    public void testSearchByDueDateFromOnly() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("dueDateFrom", "2025-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));
    }

    @Test
    public void testSearchByDueDateToOnly() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("dueDateTo", "2025-04-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Spring Boot Authentication")));
    }

    @Test
    public void testCombinedFilters() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("status", "TODO")
                .param("keyword", "authentication")
                .param("dueDateFrom", "2025-01-01")
                .param("dueDateTo", "2025-04-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Spring Boot Authentication")));
    }

    @Test
    public void testPaginationFirstAndSecondPages() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("page", "0")
                .param("size", "2")
                .param("sort", "dueDate,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(5)))
                .andExpect(jsonPath("$.totalPages", is(3)))
                .andExpect(jsonPath("$.number", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.content[0].dueDate", is("2025-03-01")))
                .andExpect(jsonPath("$.content[1].dueDate", is("2025-04-15")));

        mockMvc.perform(get("/api/tasks")
                .param("page", "1")
                .param("size", "2")
                .param("sort", "dueDate,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.number", is(1)))
                .andExpect(jsonPath("$.content[0].dueDate", is("2025-05-20")))
                .andExpect(jsonPath("$.content[1].dueDate", is("2025-06-10")));
    }

    @Test
    public void testPaginationWithDescendingSort() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("page", "0")
                .param("size", "1")
                .param("sort", "dueDate,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title", is("Unit Testing")))
                .andExpect(jsonPath("$.content[0].dueDate", is("2025-07-05")));
    }

    @Test
    public void testProjectScopedTasksPagination() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/tasks")
                .param("page", "0")
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(5)));
    }

    @Test
    public void testProjectScopedTasksSearchEndpoint() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/search")
                .param("status", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("IN_PROGRESS"))));
    }

    @Test
    public void testInvalidDateRangeThrowsBadRequest400() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("dueDateFrom", "2025-12-31")
                .param("dueDateTo", "2025-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Due date from cannot be after due date to")));
    }

    @Test
    public void testNonExistentProjectReturnsNotFound404() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("projectId", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testInvalidStatusParameterReturnsBadRequest400() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("status", "UNKNOWN_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testInvalidDateFormatReturnsBadRequest400() throws Exception {
        mockMvc.perform(get("/api/tasks")
                .param("dueDateFrom", "invalid-date-format"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }
}
