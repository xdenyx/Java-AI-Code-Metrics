package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@Import(SecurityConfig.class)
class TaskSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskService taskService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testSearchTasksSuccess() throws Exception {
        Project p = new Project("Project 1", "Desc");
        p.setId(1L);

        Task t1 = new Task("Backend Feature", "Spring Boot search", TaskStatus.TODO, LocalDate.of(2023, 12, 31), "user@research.com");
        t1.setId(10L);
        t1.setProject(p);

        Page<Task> taskPage = new PageImpl<>(Arrays.asList(t1));

        when(taskService.searchTasks(any(), any(), any(), any(), any(), any(), any(), any(), any(Pageable.class))).thenReturn(taskPage);

        mockMvc.perform(get("/api/tasks/search")
                        .param("status", "TODO")
                        .param("keyword", "backend")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].title").value("Backend Feature"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testSearchTasksProjectNotFound() throws Exception {
        when(taskService.searchTasks(eq(99L), any(), any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenThrow(new RuntimeException("Project not found"));

        mockMvc.perform(get("/api/tasks/search")
                        .param("projectId", "99"))
                .andExpect(status().isNotFound());
    }
}
