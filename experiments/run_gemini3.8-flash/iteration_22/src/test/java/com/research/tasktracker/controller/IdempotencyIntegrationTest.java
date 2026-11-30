package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.IdempotencyRecordRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.IdempotencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class IdempotencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private IdempotencyService idempotencyService;

    private String tokenAlice;
    private String tokenBob;
    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        idempotencyService.clearAll();

        RegisterRequest regAlice = new RegisterRequest("idemp_alice", "alice_idemp@corp.com", "password123", "ADMIN");
        String aRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(regAlice)))
                .andReturn().getResponse().getContentAsString();
        this.tokenAlice = com.jayway.jsonpath.JsonPath.read(aRes, "$.token");

        RegisterRequest regBob = new RegisterRequest("idemp_bob", "bob_idemp@corp.com", "password123", "MEMBER");
        String bRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(regBob)))
                .andReturn().getResponse().getContentAsString();
        this.tokenBob = com.jayway.jsonpath.JsonPath.read(bRes, "$.token");

        ProjectRequest proj = new ProjectRequest("Idempotency Project", "Testing idempotent POST requests");
        String pRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + tokenAlice)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(proj)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(pRes, "$.id")).longValue();
    }

    @Test
    public void testTaskCreationWithIdempotencyKeyPreventsDuplicateEntity() throws Exception {
        String idempotencyKey = "task-key-" + UUID.randomUUID();
        TaskRequest request = new TaskRequest("Idempotent Task", "Must create only once", TaskStatus.TODO, null, "alice_idemp@corp.com");

        long initialTaskCount = taskRepository.count();

        // Request 1: should create entity and return 201 Created
        String res1 = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Idempotent Task")))
                .andReturn().getResponse().getContentAsString();

        Long createdTaskId1 = ((Number) com.jayway.jsonpath.JsonPath.read(res1, "$.id")).longValue();
        assertEquals(initialTaskCount + 1, taskRepository.count());

        // Request 2: duplicate request with same key within 24h window -> returns identical response
        String res2 = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(createdTaskId1.intValue())))
                .andExpect(jsonPath("$.title", is("Idempotent Task")))
                .andReturn().getResponse().getContentAsString();

        Long createdTaskId2 = ((Number) com.jayway.jsonpath.JsonPath.read(res2, "$.id")).longValue();
        assertEquals(createdTaskId1, createdTaskId2);

        // Crucial verification: NO duplicate task was inserted into the database!
        assertEquals(initialTaskCount + 1, taskRepository.count());
    }

    @Test
    public void testCommentCreationWithIdempotencyKeyPreventsDuplicates() throws Exception {
        TaskRequest tReq = new TaskRequest("Commentable Task", "Desc", TaskStatus.TODO, null, null);
        String tRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(tReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskId = ((Number) com.jayway.jsonpath.JsonPath.read(tRes, "$.id")).longValue();

        String idempotencyKey = "comment-key-" + UUID.randomUUID();
        CommentRequest commentRequest = new CommentRequest("This is an idempotent comment");

        // Request 1
        String cRes1 = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(commentRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn().getResponse().getContentAsString();
        Long commentId1 = ((Number) com.jayway.jsonpath.JsonPath.read(cRes1, "$.id")).longValue();

        // Request 2 with same key
        String cRes2 = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(commentRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(commentId1.intValue())))
                .andReturn().getResponse().getContentAsString();
        Long commentId2 = ((Number) com.jayway.jsonpath.JsonPath.read(cRes2, "$.id")).longValue();

        assertEquals(commentId1, commentId2);
    }

    @Test
    public void testBlankIdempotencyKeyReturns400() throws Exception {
        TaskRequest request = new TaskRequest("Task", "Desc", TaskStatus.TODO, null, null);

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", "   ")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Idempotency-Key header cannot be blank")));
    }

    @Test
    public void testDifferentUsersWithSameKeyDoNotShareResponses() throws Exception {
        String sharedKey = "shared-user-key-1";
        TaskRequest aliceTask = new TaskRequest("Alice Task", "Desc Alice", TaskStatus.TODO, null, null);
        TaskRequest bobTask = new TaskRequest("Bob Task", "Desc Bob", TaskStatus.TODO, null, null);

        String aRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", sharedKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(aliceTask)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Alice Task")))
                .andReturn().getResponse().getContentAsString();
        Long aliceTaskId = ((Number) com.jayway.jsonpath.JsonPath.read(aRes, "$.id")).longValue();

        // Bob uses the same key, but is a different user -> Bob creates his own task
        String bRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenBob)
                .header("Idempotency-Key", sharedKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bobTask)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Bob Task")))
                .andReturn().getResponse().getContentAsString();
        Long bobTaskId = ((Number) com.jayway.jsonpath.JsonPath.read(bRes, "$.id")).longValue();

        org.junit.jupiter.api.Assertions.assertNotEquals(aliceTaskId, bobTaskId);
    }

    @Test
    public void testExpiredIdempotencyKeyCreatesNewEntityAfter24Hours() throws Exception {
        String idempotencyKey = "expire-test-" + UUID.randomUUID();
        TaskRequest request = new TaskRequest("Task Expire", "Desc", TaskStatus.TODO, null, null);

        String res1 = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskId1 = ((Number) com.jayway.jsonpath.JsonPath.read(res1, "$.id")).longValue();

        // Backdate the idempotency record expiration past the 24-hour window
        IdempotencyRecord record = idempotencyRecordRepository.findByIdempotencyKeyAndPrincipal(idempotencyKey, "idemp_alice").orElseThrow();
        record.setExpiresAt(LocalDateTime.now().minusHours(2));
        idempotencyRecordRepository.save(record);

        // Re-sending after expiration should execute as new and create a new task
        String res2 = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskId2 = ((Number) com.jayway.jsonpath.JsonPath.read(res2, "$.id")).longValue();

        org.junit.jupiter.api.Assertions.assertNotEquals(taskId1, taskId2);
    }

    @Test
    public void testValidationFailureIsNotCachedAndCanBeRetriedWithSameKey() throws Exception {
        String idempotencyKey = "retry-fail-key-" + UUID.randomUUID();
        TaskRequest badRequest = new TaskRequest("", "Missing title", TaskStatus.TODO, null, null);

        // 1. Initial attempt fails validation (400 Bad Request)
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badRequest)))
                .andExpect(status().isBadRequest());

        // 2. Fixed attempt with the same idempotency key succeeds (201 Created)
        TaskRequest goodRequest = new TaskRequest("Fixed Valid Task", "Now valid", TaskStatus.TODO, null, null);
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + tokenAlice)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(goodRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Fixed Valid Task")));
    }
}
