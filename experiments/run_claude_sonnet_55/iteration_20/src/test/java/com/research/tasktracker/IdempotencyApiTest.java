package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.ratelimit.IdempotencyStore;
import com.research.tasktracker.ratelimit.RateLimitService;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IdempotencyApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private IdempotencyStore store;

    @Autowired
    private RateLimitService limiter;

    private Project project;
    private int originalMax;

    private final RequestPostProcessor alice = user("idem-alice").roles("MEMBER");
    private final RequestPostProcessor bob = user("idem-bob").roles("MEMBER");

    @BeforeEach
    void setUp() {
        originalMax = limiter.getMaxRequests();
        limiter.setMaxRequests(1000);
        limiter.clear();
        store.clear();
        commentRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
    }

    @AfterEach
    void tearDown() {
        limiter.setMaxRequests(originalMax);
        limiter.clear();
        store.clear();
    }

    private String tasksUrl() {
        return "/api/projects/" + project.getId() + "/tasks";
    }

    private String create(String url, String body, String key, RequestPostProcessor who, int expected)
            throws Exception {
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b = post(url).with(who)
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            b = b.header("Idempotency-Key", key);
        }
        return mockMvc.perform(b).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }

    @Test
    void sameKeyReturnsSameTaskAndCreatesOnce() throws Exception {
        String first = create(tasksUrl(), "{\"title\":\"A\"}", "key-1", alice, 201);
        String second = create(tasksUrl(), "{\"title\":\"A\"}", "key-1", alice, 201);
        assertEquals(objectMapper.readTree(first).get("id").asLong(),
                objectMapper.readTree(second).get("id").asLong());
        assertEquals(1, taskRepository.count());
    }

    @Test
    void replayIsMarked() throws Exception {
        create(tasksUrl(), "{\"title\":\"A\"}", "key-r", alice, 201);
        mockMvc.perform(post(tasksUrl()).with(alice).header("Idempotency-Key", "key-r")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.title").value("A"));
    }

    @Test
    void differentKeysOrNoKeyCreateSeparateEntities() throws Exception {
        create(tasksUrl(), "{\"title\":\"A\"}", "k1", alice, 201);
        create(tasksUrl(), "{\"title\":\"A\"}", "k2", alice, 201);
        create(tasksUrl(), "{\"title\":\"A\"}", null, alice, 201);
        create(tasksUrl(), "{\"title\":\"A\"}", null, alice, 201);
        assertEquals(4, taskRepository.count());
    }

    @Test
    void keyIsScopedPerUser() throws Exception {
        create(tasksUrl(), "{\"title\":\"A\"}", "shared", alice, 201);
        create(tasksUrl(), "{\"title\":\"A\"}", "shared", bob, 201);
        assertEquals(2, taskRepository.count());
    }

    @Test
    void sameKeyWithDifferentBodyIs409() throws Exception {
        create(tasksUrl(), "{\"title\":\"A\"}", "dup", alice, 201);
        create(tasksUrl(), "{\"title\":\"B\"}", "dup", alice, 409);
        assertEquals(1, taskRepository.count());
    }

    @Test
    void blankOrOversizedKeyIs400() throws Exception {
        create(tasksUrl(), "{\"title\":\"A\"}", "   ", alice, 400);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            sb.append('x');
        }
        create(tasksUrl(), "{\"title\":\"A\"}", sb.toString(), alice, 400);
        assertEquals(0, taskRepository.count());
    }

    @Test
    void failedRequestsAreNotCached() throws Exception {
        create(tasksUrl(), "{\"title\":\"\"}", "retry", alice, 400);
        create(tasksUrl(), "{\"title\":\"Fixed\"}", "retry", alice, 201);
        assertEquals(1, taskRepository.count());
        create("/api/projects/99999/tasks", "{\"title\":\"A\"}", "missing", alice, 404);
    }

    @Test
    void forbiddenRequestsAreNotCached() throws Exception {
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        create(tasksUrl(), "{\"title\":\"A\"}", "f1", alice, 403);
        create(tasksUrl(), "{\"title\":\"A\"}", "f1", user("owner").roles("MEMBER"), 403 == 0 ? 0 : 201);
        assertEquals(1, taskRepository.count());
    }

    @Test
    void commentCreationIsIdempotent() throws Exception {
        Task t = new Task();
        t.setProject(project);
        t.setTitle("T");
        t = taskRepository.save(t);
        String url = "/api/tasks/" + t.getId() + "/comments";
        create(url, "{\"text\":\"hello\"}", "c1", alice, 201);
        create(url, "{\"text\":\"hello\"}", "c1", alice, 201);
        assertEquals(1, commentRepository.count());
    }

    @Test
    void unauthenticatedWithKeyIs401() throws Exception {
        mockMvc.perform(post(tasksUrl()).header("Idempotency-Key", "x")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(tasksUrl()).with(alice)).andExpect(status().isOk());
    }
}
