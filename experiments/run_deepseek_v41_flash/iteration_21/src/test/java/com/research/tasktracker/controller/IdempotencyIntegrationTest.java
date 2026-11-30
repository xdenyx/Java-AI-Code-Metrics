package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.CommentCounter;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IdempotencyIntegrationTest {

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
        project = projectRepository.save(new Project("Idempotency Project", "desc"));
    }

    private String taskBody(String title) throws Exception {
        return objectMapper.writeValueAsString(new TaskRequest(title, "d", TaskStatus.TODO, null));
    }

    @Test
    void duplicateRequestWithSameKeyCreatesSingleTask() throws Exception {
        String body = taskBody("Idempotent task");

        MvcResult first = mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "key-1")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode firstBody = objectMapper.readTree(first.getResponse().getContentAsString());
        long firstId = firstBody.get("id").asLong();

        MvcResult second = mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "key-1")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode secondBody = objectMapper.readTree(second.getResponse().getContentAsString());

        assertEquals(firstId, secondBody.get("id").asLong());
        assertEquals(1L, taskRepository.count());
    }

    @Test
    void differentKeysCreateSeparateTasks() throws Exception {
        String body = taskBody("Two tasks");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "key-a")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "key-b")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertEquals(2L, taskRepository.count());
    }

    @Test
    void withoutHeaderDuplicatesAreCreated() throws Exception {
        String body = taskBody("No key");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertEquals(2L, taskRepository.count());
    }

    @Test
    void differentUsersShareKeysButAreIsolated() throws Exception {
        String body = taskBody("Shared key");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "shared")
                        .with(user("alice@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "shared")
                        .with(user("bob@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertEquals(2L, taskRepository.count());
    }

    @Test
    void failedRequestIsNotCached() throws Exception {
        String blankBody = objectMapper.writeValueAsString(new TaskRequest("", "d", TaskStatus.TODO, null));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "retry-key")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankBody))
                .andExpect(status().isBadRequest());

        String validBody = taskBody("Valid task");
        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .header("Idempotency-Key", "retry-key")
                        .with(user("idem@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated());

        assertEquals(1L, taskRepository.count());
    }

    @Test
    void commentIdempotencyPreventsDuplicateComments() throws Exception {
        Task task = new Task(project, "Comment task");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);
        String body = objectMapper.writeValueAsString(new CommentRequest("hello"));

        mockMvc.perform(post("/api/tasks/" + saved.getId() + "/comments")
                        .header("Idempotency-Key", "comment-key")
                        .with(user("commenter@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/tasks/" + saved.getId() + "/comments")
                        .header("Idempotency-Key", "comment-key")
                        .with(user("commenter@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertEquals(1L, CommentCounter.count(mockMvc, saved.getId()));
    }
}
