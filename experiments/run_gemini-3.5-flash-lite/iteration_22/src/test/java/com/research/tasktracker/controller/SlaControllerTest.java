package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.SlaPolicyDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.SlaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SlaController.class)
@Import(SecurityConfig.class)
class SlaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SlaService slaService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetSlaPoliciesByProjectId() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        SlaPolicy policy = new SlaPolicy(p, TaskPriority.URGENT, 2, 24);
        policy.setId(10L);

        when(slaService.getPoliciesByProjectId(1L)).thenReturn(Arrays.asList(policy));

        mockMvc.perform(get("/api/projects/1/sla-policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].priority").value("URGENT"))
                .andExpect(jsonPath("$[0].responseHours").value(2))
                .andExpect(jsonPath("$[0].resolutionHours").value(24));
    }

    @Test
    @WithMockUser(username = "owner@research.com")
    void testCreateSlaPolicySuccess() throws Exception {
        SlaPolicyDto dto = new SlaPolicyDto();
        dto.setPriority(TaskPriority.HIGH);
        dto.setResponseHours(4);
        dto.setResolutionHours(48);

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        SlaPolicy saved = new SlaPolicy(p, TaskPriority.HIGH, 4, 48);
        saved.setId(15L);

        when(slaService.createOrUpdatePolicy(eq(1L), eq(TaskPriority.HIGH), eq(4), eq(48)))
                .thenReturn(saved);

        mockMvc.perform(post("/api/projects/1/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testCheckAndEscalateSlaBreaches() throws Exception {
        when(slaService.checkAndEscalateSlaBreaches(1L)).thenReturn(2);

        mockMvc.perform(post("/api/projects/1/sla-escalate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalatedTasksCount").value(2));
    }
}
