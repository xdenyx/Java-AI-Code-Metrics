package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.AnalyticsBurndownPointDto;
import com.research.tasktracker.dto.AnalyticsWorkloadDto;
import com.research.tasktracker.dto.ProjectAnalyticsDto;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.AnalyticsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
@Import(SecurityConfig.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsService analyticsService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetProjectAnalyticsSuccess() throws Exception {
        List<AnalyticsWorkloadDto> workload = Arrays.asList(
                new AnalyticsWorkloadDto("dev@research.com", 3L, 20.0, 15.0)
        );
        ProjectAnalyticsDto dto = new ProjectAnalyticsDto(1L, 12.5, 4.2, workload);

        when(analyticsService.getProjectAnalytics(1L)).thenReturn(dto);

        mockMvc.perform(get("/api/projects/1/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.averageVelocity").value(12.5))
                .andExpect(jsonPath("$.averageLeadTimeDays").value(4.2))
                .andExpect(jsonPath("$.workloadDistribution[0].assigneeEmail").value("dev@research.com"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetSprintBurndownSuccess() throws Exception {
        List<AnalyticsBurndownPointDto> points = Arrays.asList(
                new AnalyticsBurndownPointDto(LocalDate.of(2023, 11, 1), 40.0, 40.0),
                new AnalyticsBurndownPointDto(LocalDate.of(2023, 11, 2), 20.0, 25.0)
        );

        when(analyticsService.getSprintBurndown(10L)).thenReturn(points);

        mockMvc.perform(get("/api/sprints/10/burndown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idealRemainingHours").value(40.0))
                .andExpect(jsonPath("$[1].actualRemainingHours").value(25.0));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetProjectAnalyticsNotFound() throws Exception {
        when(analyticsService.getProjectAnalytics(99L)).thenThrow(new RuntimeException("Project not found"));

        mockMvc.perform(get("/api/projects/99/analytics"))
                .andExpect(status().isNotFound());
    }
}
