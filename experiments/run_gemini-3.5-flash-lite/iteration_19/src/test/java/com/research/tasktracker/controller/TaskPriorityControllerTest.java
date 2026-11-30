package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@Import(SecurityConfig.class)
class TaskPriorityControllerTest {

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
    void testCreateTaskWithPrioritySuccess() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("High Priority Task");
        dto.setPriority(TaskPriority.HIGH);
        dto.setStatus(TaskStatus.TODO);
        dto.setDueDate(LocalDate.now().plusDays(5));

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Task saved = new Task("High Priority Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(5), null);
        saved.setId(100L);
        saved.setProject(p);

        when(taskService.createTask(eq(1L), any(Task.class))).thenReturn(saved);

        mockMvc.perform(post("/api/projects/1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testUpdateTaskInvalidDeadlineShiftBadRequest() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Task Shift");
        dto.setPriority(TaskPriority.URGENT);
        dto.setDueDate(LocalDate.now());

        when(taskService.updateTask(eq(50L), any(Task.class)))
                .thenThrow(new IllegalArgumentException("Invalid deadline shift: new due date cannot be earlier than the existing due date"));

        mockMvc.perform(put("/api/tasks/50")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invalid deadline shift")));
    }
}
