package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.TransitionTaskRequest;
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
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskWorkflowController.class)
@Import(SecurityConfig.class)
class TaskWorkflowControllerTest {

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
    void testTransitionTaskSuccess() throws Exception {
        TransitionTaskRequest req = new TransitionTaskRequest(TaskStatus.DONE, "All tests passed successfully");

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Task task = new Task("Task 1", "Desc", TaskStatus.IN_PROGRESS, null, null);
        task.setId(10L);
        task.setProject(p);
        task.setStatus(TaskStatus.DONE);

        when(taskService.transitionTask(eq(10L), eq(TaskStatus.DONE), eq("All tests passed successfully")))
                .thenReturn(task);

        mockMvc.perform(patch("/api/tasks/10/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testTransitionTaskMissingResolutionCommentBadRequest() throws Exception {
        TransitionTaskRequest req = new TransitionTaskRequest(TaskStatus.BLOCKED, null);

        when(taskService.transitionTask(eq(10L), eq(TaskStatus.BLOCKED), eq(null)))
                .thenThrow(new IllegalArgumentException("A resolution comment is required when moving a task to BLOCKED"));

        mockMvc.perform(patch("/api/tasks/10/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("resolution comment is required")));
    }

    @Test
    @WithMockUser(username = "member@research.com", authorities = {"ROLE_MEMBER"})
    void testArchiveTaskAsMemberForbidden() throws Exception {
        TransitionTaskRequest req = new TransitionTaskRequest(TaskStatus.ARCHIVED, "Archiving");

        when(taskService.transitionTask(eq(10L), eq(TaskStatus.ARCHIVED), eq("Archiving")))
                .thenThrow(new SecurityException("Only Admins, Owners, or Maintainers can archive tasks"));

        mockMvc.perform(patch("/api/tasks/10/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("archive tasks")));
    }
}
