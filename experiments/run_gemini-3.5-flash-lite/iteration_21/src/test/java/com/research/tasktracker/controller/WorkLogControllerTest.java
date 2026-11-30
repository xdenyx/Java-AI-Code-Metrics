package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.WorkLogDto;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.WorkLogService;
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
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WorkLogController.class)
@Import(SecurityConfig.class)
class WorkLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WorkLogService workLogService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetWorkLogsByTaskId() throws Exception {
        Task task = new Task();
        task.setId(1L);

        WorkLog workLog = new WorkLog(task, "user@research.com", 3.5, LocalDate.now(), "Development");
        workLog.setId(10L);

        when(workLogService.getWorkLogsByTaskId(1L)).thenReturn(Arrays.asList(workLog));

        mockMvc.perform(get("/api/tasks/1/worklogs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].hoursSpent").value(3.5))
                .andExpect(jsonPath("$[0].authorEmail").value("user@research.com"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddWorkLogSuccess() throws Exception {
        WorkLogDto dto = new WorkLogDto();
        dto.setHoursSpent(4.0);
        dto.setWorkDate(LocalDate.now());
        dto.setDescription("Testing");

        Task task = new Task();
        task.setId(1L);

        WorkLog saved = new WorkLog(task, "user@research.com", 4.0, LocalDate.now(), "Testing");
        saved.setId(20L);

        when(workLogService.addWorkLog(eq(1L), anyDouble(), any(LocalDate.class), eq("Testing")))
                .thenReturn(saved);

        mockMvc.perform(post("/api/tasks/1/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.hoursSpent").value(4.0));
    }

    @Test
    @WithMockUser(username = "other@research.com")
    void testUpdateWorkLogForbidden() throws Exception {
        WorkLogDto dto = new WorkLogDto();
        dto.setHoursSpent(2.0);

        when(workLogService.updateWorkLog(eq(15L), anyDouble(), any(), any()))
                .thenThrow(new SecurityException("Unauthorized to edit this work log"));

        mockMvc.perform(put("/api/worklogs/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());
    }
}
