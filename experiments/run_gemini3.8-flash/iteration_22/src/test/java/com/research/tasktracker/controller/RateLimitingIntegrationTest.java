package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.RateLimiterService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class RateLimitingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    private String aliceToken;
    private String bobToken;
    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        rateLimiterService.reset();
        rateLimiterService.setTaskLimit(3);
        rateLimiterService.setCommentLimit(2);

        RegisterRequest alice = new RegisterRequest("rate_alice", "alice_rate@example.com", "password123", "ADMIN");
        String aRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(alice)))
                .andReturn().getResponse().getContentAsString();
        this.aliceToken = com.jayway.jsonpath.JsonPath.read(aRes, "$.token");

        RegisterRequest bob = new RegisterRequest("rate_bob", "bob_rate@example.com", "password123", "MEMBER");
        String bRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bob)))
                .andReturn().getResponse().getContentAsString();
        this.bobToken = com.jayway.jsonpath.JsonPath.read(bRes, "$.token");

        ProjectRequest proj = new ProjectRequest("Rate Limit Project", "Testing 429");
        String pRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(proj)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(pRes, "$.id")).longValue();

        TaskRequest tReq = new TaskRequest("Seed Task", "Desc", TaskStatus.TODO, null, null);
        String tRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(tReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.taskId = ((Number) com.jayway.jsonpath.JsonPath.read(tRes, "$.id")).longValue();
    }

    @AfterEach
    public void tearDown() {
        rateLimiterService.reset();
        rateLimiterService.setTaskLimit(100000);
        rateLimiterService.setCommentLimit(100000);
    }

    @Test
    public void testTaskCreationRateLimitReturns429WhenExceeded() throws Exception {
        rateLimiterService.reset();
        rateLimiterService.setTaskLimit(2);

        TaskRequest t1 = new TaskRequest("Task 1", "Desc", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t1)))
                .andExpect(status().isCreated());

        TaskRequest t2 = new TaskRequest("Task 2", "Desc", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t2)))
                .andExpect(status().isCreated());

        // 3rd request should fail with 429 Too Many Requests
        TaskRequest t3 = new TaskRequest("Task 3", "Desc", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t3)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status", is(429)))
                .andExpect(jsonPath("$.error", is("Too Many Requests")))
                .andExpect(jsonPath("$.message", containsString("Rate limit exceeded for task creation")));
    }

    @Test
    public void testPerUserRateLimitIsolation() throws Exception {
        rateLimiterService.reset();
        rateLimiterService.setTaskLimit(1);

        TaskRequest t1 = new TaskRequest("Alice Task", "Desc", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t1)))
                .andExpect(status().isCreated());

        // Alice is rate limited
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new TaskRequest("Alice Extra", "Desc", TaskStatus.TODO, null, null))))
                .andExpect(status().isTooManyRequests());

        // Bob is NOT rate limited
        TaskRequest bobTask = new TaskRequest("Bob Task", "Desc", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + bobToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bobTask)))
                .andExpect(status().isCreated());
    }

    @Test
    public void testCommentCreationRateLimitReturns429() throws Exception {
        rateLimiterService.reset();
        rateLimiterService.setCommentLimit(2);

        CommentRequest c1 = new CommentRequest("Comment 1");
        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(c1)))
                .andExpect(status().isCreated());

        CommentRequest c2 = new CommentRequest("Comment 2");
        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(c2)))
                .andExpect(status().isCreated());

        CommentRequest c3 = new CommentRequest("Comment 3");
        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(c3)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status", is(429)))
                .andExpect(jsonPath("$.error", is("Too Many Requests")))
                .andExpect(jsonPath("$.message", containsString("Rate limit exceeded for comment creation")));
    }
}
