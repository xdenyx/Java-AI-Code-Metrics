package com.research.tasktracker;

import com.research.tasktracker.model.Project;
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
class RateLimitApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private RateLimitService limiter;

    @Autowired
    private IdempotencyStore store;

    private Project project;
    private Task task;
    private int originalMax;

    private final RequestPostProcessor carl = user("rl-carl").roles("MEMBER");
    private final RequestPostProcessor dina = user("rl-dina").roles("MEMBER");

    @BeforeEach
    void setUp() {
        originalMax = limiter.getMaxRequests();
        commentRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
        Task t = new Task();
        t.setProject(project);
        t.setTitle("T");
        task = taskRepository.save(t);
        limiter.setMaxRequests(3);
        limiter.clear();
        store.clear();
    }

    @AfterEach
    void tearDown() {
        limiter.setMaxRequests(originalMax);
        limiter.clear();
        store.clear();
    }

    private org.springframework.test.web.servlet.ResultActions createTask(RequestPostProcessor who, String key)
            throws Exception {
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b =
                post("/api/projects/" + project.getId() + "/tasks").with(who)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"N\"}");
        if (key != null) {
            b = b.header("Idempotency-Key", key);
        }
        return mockMvc.perform(b);
    }

    @Test
    void fourthCreationIsRejectedWith429() throws Exception {
        for (int i = 0; i < 3; i++) {
            createTask(carl, null).andExpect(status().isCreated());
        }
        createTask(carl, null).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));
        assertEquals(4, taskRepository.count());
    }

    @Test
    void limitIsPerUser() throws Exception {
        for (int i = 0; i < 3; i++) {
            createTask(carl, null).andExpect(status().isCreated());
        }
        createTask(carl, null).andExpect(status().isTooManyRequests());
        createTask(dina, null).andExpect(status().isCreated());
    }

    @Test
    void commentsShareTheCreationBucket() throws Exception {
        String url = "/api/tasks/" + task.getId() + "/comments";
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post(url).with(carl).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"c\"}"))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post(url).with(carl).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"c\"}"))
                .andExpect(status().isTooManyRequests());
        createTask(carl, null).andExpect(status().isTooManyRequests());
    }

    @Test
    void readsAndOtherEndpointsAreNotLimited() throws Exception {
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks").with(carl))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/projects/" + project.getId() + "/labels").with(carl)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"l" + i + "\",\"color\":\"#112233\"}"))
                    .andExpect(status().isCreated());
        }
    }

    @Test
    void idempotentReplayDoesNotConsumeQuota() throws Exception {
        for (int i = 0; i < 10; i++) {
            createTask(carl, "same").andExpect(status().isCreated());
        }
        assertEquals(2, taskRepository.count());
        createTask(carl, null).andExpect(status().isCreated());
        createTask(carl, null).andExpect(status().isCreated());
        createTask(carl, null).andExpect(status().isTooManyRequests());
    }

    @Test
    void rejectedRequestIsNotCachedUnderItsKey() throws Exception {
        for (int i = 0; i < 3; i++) {
            createTask(carl, null).andExpect(status().isCreated());
        }
        createTask(carl, "later").andExpect(status().isTooManyRequests());
        limiter.clear();
        createTask(carl, "later").andExpect(status().isCreated());
    }

    @Test
    void unauthenticatedIs401NotRateLimited() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"N\"}"))
                .andExpect(status().isUnauthorized());
    }
}
