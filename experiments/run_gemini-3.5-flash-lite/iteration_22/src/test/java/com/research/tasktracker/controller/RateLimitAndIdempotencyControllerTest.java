package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.IdempotentRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.IdempotencyService;
import com.research.tasktracker.service.RateLimitService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@Import(SecurityConfig.class)
class RateLimitAndIdempotencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskService taskService;

    @MockBean
    private RateLimitService rateLimitService;

    @MockBean
    private IdempotencyService idempotencyService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testRateLimitExceededReturnsTooManyRequests() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Task Limit");
        dto.setStatus(TaskStatus.TODO);

        Mockito.doThrow(new IllegalStateException("Rate limit exceeded: maximum 10 creations allowed per minute"))
                .when(rateLimitService).checkRateLimit();

        mockMvc.perform(post("/api/projects/1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().is(429))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Rate limit exceeded")));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testIdempotencyKeyCacheHitReturnsCachedResponse() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Idempotent Task");
        dto.setStatus(TaskStatus.TODO);

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Task task = new Task("Idempotent Task", "Desc", TaskStatus.TODO, null, null);
        task.setId(77L);
        task.setProject(p);

        TaskDto responseDto = TaskDto.fromEntity(task);
        String jsonResp = objectMapper.writeValueAsString(responseDto);

        IdempotentRequest cachedReq = new IdempotentRequest("user@research.com", "my-uuid-key", jsonResp, 201);

        when(idempotencyService.getCachedResponse(eq("my-uuid-key"))).thenReturn(Optional.of(cachedReq));

        mockMvc.perform(post("/api/projects/1/tasks")
                        .header("Idempotency-Key", "my-uuid-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(77))
                .andExpect(jsonPath("$.title").value("Idempotent Task"));
    }
}
