package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.PortfolioReportDto;
import com.research.tasktracker.dto.ProjectSnapshotDto;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.PortfolioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PortfolioController.class)
@Import(SecurityConfig.class)
class PortfolioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PortfolioService portfolioService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetPortfolioReportSuccess() throws Exception {
        PortfolioReportDto report = new PortfolioReportDto(2, 2, 10L, 5L, 50.0, 40.0, Arrays.asList(
                new PortfolioReportDto.ProjectSummaryDto(1L, "Project 1", "Desc", 5L, 2L, 25.0, 20.0)
        ));

        when(portfolioService.getPortfolioReport()).thenReturn(report);

        mockMvc.perform(get("/api/portfolio/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(2))
                .andExpect(jsonPath("$.activeProjects").value(2))
                .andExpect(jsonPath("$.totalTasks").value(10));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testExportProjectSuccess() throws Exception {
        ProjectSnapshotDto snapshot = new ProjectSnapshotDto();
        snapshot.setName("Exported Project");

        when(portfolioService.exportProject(1L)).thenReturn(snapshot);

        mockMvc.perform(get("/api/portfolio/projects/1/export"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Exported Project"));
    }

    @Test
    @WithMockUser(username = "admin@research.com", authorities = {"ROLE_ADMIN"})
    void testImportProjectSuccess() throws Exception {
        ProjectSnapshotDto snapshot = new ProjectSnapshotDto();
        snapshot.setName(
                "Imported Project");

        when(portfolioService.importProject(any(ProjectSnapshotDto.class), eq("SKIP"))).thenReturn(snapshot);

        mockMvc.perform(post("/api/portfolio/projects/import")
                        .param("conflictStrategy", "SKIP")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(snapshot)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Imported Project"));
    }
}
