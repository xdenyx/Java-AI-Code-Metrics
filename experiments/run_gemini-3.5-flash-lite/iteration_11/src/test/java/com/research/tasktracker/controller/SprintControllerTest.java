package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.SprintDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.SprintService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SprintController.class)
@Import(SecurityConfig.class)
class SprintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SprintService sprintService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetSprintsByProjectId() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Sprint sprint = new Sprint(p, "Sprint 1", "Desc", SprintStatus.PLANNED, LocalDate.now(), LocalDate.now().plusWeeks(2));
        sprint.setId(10L);

        when(sprintService.getSprintsByProjectId(1L)).thenReturn(Arrays.asList(sprint));

        mockMvc.perform(get("/api/projects/1/sprints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].name").value("Sprint 1"))
                .andExpect(jsonPath("$[0].status").value("PLANNED"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testCreateSprintActiveConflictBadRequest() throws Exception {
        SprintDto dto = new SprintDto();
        dto.setName(
                "Active Sprint");
        dto.setStatus(SprintStatus.ACTIVE);
        dto.setStartDate(LocalDate.now());
        dto.setEndDate(LocalDate.now().plusWeeks(2));

        when(sprintService.createSprint(eq(1L), any(Sprint.class)))
                .thenThrow(new IllegalStateException("Another sprint is already active in this project"));

        mockMvc.perform(post("/api/projects/1/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAssignTaskToSprintSuccess() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Sprint sprint = new Sprint(p, "Sprint 1", "Desc", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusWeeks(2));
        sprint.setId(5L);

        Task task = new Task("Task 1", "Desc", TaskStatus.TODO, null, null);
        task.setId(20L);
        task.setSprint(sprint);

        when(sprintService.assignTaskToSprint(5L, 20L)).thenReturn(task);

        mockMvc.perform(post("/api/sprints/5/tasks/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.sprintId").value(5));
    }
}
