package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private RateLimiterService rateLimiterService;

    private Project project;

    @BeforeEach
    void setUp() {
        rateLimiterService.clear();
        project = projectRepository.save(new Project("Rate Limit Project", "desc"));
    }

    @Test
    void taskCreationBeyondLimitReturns429() throws Exception {
        String user = "ratelimit-task@example.com";
        for (int i = 0; i < rateLimiterService.getTaskLimit(); i++) {
            rateLimiterService.checkTaskCreation(user);
        }

        String body = objectMapper.writeValueAsString(new TaskRequest("blocked", "d", TaskStatus.TODO, null));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .with(user(user).roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void taskCreationUnderLimitSucceeds() throws Exception {
        String user = "ratelimit-ok@example.com";
        String body = objectMapper.writeValueAsString(new TaskRequest("ok", "d", TaskStatus.TODO, null));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .with(user(user).roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void commentCreationBeyondLimitReturns429() throws Exception {
        Task task = new Task(project, "Task");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);

        String user = "ratelimit-comment@example.com";
        for (int i = 0; i < rateLimiterService.getCommentLimit(); i++) {
            rateLimiterService.checkCommentCreation(user);
        }

        String body = objectMapper.writeValueAsString(new CommentRequest("blocked"));

        mockMvc.perform(post("/api/tasks/" + saved.getId() + "/comments")
                        .with(user(user).roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void separateUsersHaveIndependentBuckets() throws Exception {
        String blockedUser = "blocked-user@example.com";
        for (int i = 0; i < rateLimiterService.getTaskLimit(); i++) {
            rateLimiterService.checkTaskCreation(blockedUser);
        }

        String body = objectMapper.writeValueAsString(new TaskRequest("fine", "d", TaskStatus.TODO, null));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .with(user("free-user@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }
}
