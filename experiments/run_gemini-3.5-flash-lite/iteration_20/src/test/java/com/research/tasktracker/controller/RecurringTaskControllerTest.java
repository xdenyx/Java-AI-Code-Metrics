package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.RecurringTaskTemplateDto;
import com.research.tasktracker.model.*;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.RecurringTaskService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RecurringTaskController.class)
@Import(SecurityConfig.class)
class RecurringTaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RecurringTaskService recurringTaskService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetTemplatesByProjectId() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        RecurringTaskTemplate template = new RecurringTaskTemplate(p, "Daily Standup", "Desc", TaskPriority.HIGH, "dev@research.com", 1.0, RecurrenceFrequency.DAILY, LocalDate.now(), null, true);
        template.setId(10L);

        when(recurringTaskService.getTemplatesByProjectId(1L)).thenReturn(Arrays.asList(template));

        mockMvc.perform(get("/api/projects/1/recurring-templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].title").value("Daily Standup"))
                .andExpect(jsonPath("$[0].frequency").value("DAILY"));
    }

    @Test
    @WithMockUser(username = "owner@research.com")
    void testCreateTemplateSuccess() throws Exception {
        RecurringTaskTemplateDto dto = new RecurringTaskTemplateDto();
        dto.setTitle("Weekly Review");
        dto.setFrequency(RecurrenceFrequency.WEEKLY);
        dto.setPriority(TaskPriority.MEDIUM);
        dto.setNextTriggerDate(LocalDate.now());

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        RecurringTaskTemplate saved = new RecurringTaskTemplate(p, "Weekly Review", "Desc", TaskPriority.MEDIUM, null, null, RecurrenceFrequency.WEEKLY, LocalDate.now(), null, true);
        saved.setId(15L);

        when(recurringTaskService.createTemplate(eq(1L), any(RecurringTaskTemplate.class))).thenReturn(saved);

        mockMvc.perform(post("/api/projects/1/recurring-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.frequency").value("WEEKLY"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testProcessRecurringTasks() throws Exception {
        when(recurringTaskService.processDueRecurringTasks(any(LocalDate.class))).thenReturn(3);

        mockMvc.perform(post("/api/recurring-templates/process")
                        .param("date", "2023-11-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instantiatedTasksCount").value(3));
    }
}
