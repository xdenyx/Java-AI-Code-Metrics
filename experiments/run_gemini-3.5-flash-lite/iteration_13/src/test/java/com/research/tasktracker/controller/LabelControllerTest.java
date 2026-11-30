package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.LabelDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.LabelService;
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

@WebMvcTest(LabelController.class)
@Import(SecurityConfig.class)
class LabelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LabelService labelService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetLabelsByProjectId() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Label label = new Label(p, "Bug", "#FF0000");
        label.setId(10L);

        when(labelService.getLabelsByProjectId(1L)).thenReturn(Arrays.asList(label));

        mockMvc.perform(get("/api/projects/1/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].name").value("Bug"))
                .andExpect(jsonPath("$[0].hexColor").value("#FF0000"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testCreateLabelSuccess() throws Exception {
        LabelDto dto = new LabelDto();
        dto.setName("Feature");
        dto.setHexColor("#00FF00");

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Label saved = new Label(p, "Feature", "#00FF00");
        saved.setId(15L);

        when(labelService.createLabel(eq(1L), any(Label.class))).thenReturn(saved);

        mockMvc.perform(post("/api/projects/1/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.name").value("Feature"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddLabelToTaskSuccess() throws Exception {
        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Label label = new Label(p, "Feature", "#00FF00");
        label.setId(15L);

        Task task = new Task("Task 1", "Desc", TaskStatus.TODO, null, null);
        task.setId(100L);
        task.getLabels().add(label);

        when(labelService.addLabelToTask(100L, 15L)).thenReturn(task);

        mockMvc.perform(post("/api/tasks/100/labels/15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.labels[0].id").value(15));
    }
}
