package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WebhookDeliveryRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private WebhookSubscriptionRepository subRepository;

    @Autowired
    private WebhookDeliveryRepository deliveryRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;

    private final RequestPostProcessor boss = user("boss").roles("ADMIN");
    private final RequestPostProcessor owner = user("olivia").roles("MEMBER");
    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor outsider = user("outsider").roles("MEMBER");

    @BeforeEach
    void setUp() {
        deliveryRepository.deleteAll();
        subRepository.deleteAll();
        notificationRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
        memberRepository.save(new ProjectMember(project.getId(), "olivia", ProjectRole.OWNER));
        memberRepository.save(new ProjectMember(project.getId(), "alice", ProjectRole.CONTRIBUTOR));
    }

    private String base() {
        return "/api/projects/" + project.getId() + "/webhooks";
    }

    private String body(String url, String events) {
        return "{\"url\":\"" + url + "\",\"events\":" + events + "}";
    }

    private long create(String url, String events) throws Exception {
        String res = mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body(url, events)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void ownerCreatesAndReadsWebhook() throws Exception {
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://example.com/h", "[\"TASK_ASSIGNED\",\"PING\"]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.secret").isNotEmpty())
                .andExpect(jsonPath("$.events", hasSize(2)))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get(base()).with(boss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].secret").doesNotExist());
    }

    @Test
    void validationErrorsAre400() throws Exception {
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("ftp://example.com", "[\"PING\"]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://example.com", "[]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://example.com", "[\"NOPE\"]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("", "[\"PING\"]")))
                .andExpect(status().isBadRequest());
        assertEquals(0, subRepository.count());
    }

    @Test
    void duplicateUrlIs409() throws Exception {
        create("https://example.com/a", "[\"PING\"]");
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://example.com/a", "[\"PING\"]")))
                .andExpect(status().isConflict());
    }

    @Test
    void permissions() throws Exception {
        mockMvc.perform(post(base()).with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(body("https://example.com/a", "[\"PING\"]")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(base()).with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(get(base()).with(outsider)).andExpect(status().isForbidden());
        mockMvc.perform(post(base() + "/deliveries/process").with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(get(base())).andExpect(status().isUnauthorized());
    }

    @Test
    void notFoundCases() throws Exception {
        mockMvc.perform(get(base() + "/99999").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(delete(base() + "/99999").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(post(base() + "/99999/ping").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(post(base() + "/deliveries/99999/retry").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/webhooks").with(boss)).andExpect(status().isNotFound());
    }

    @Test
    void updateAndDelete() throws Exception {
        long id = create("https://example.com/a", "[\"PING\"]");
        mockMvc.perform(put(base() + "/" + id).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/b\",\"events\":[\"TASK_OVERDUE\"],\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://example.com/b"))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(delete(base() + "/" + id).with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(delete(base() + "/" + id).with(owner)).andExpect(status().isNoContent());
        mockMvc.perform(get(base() + "/" + id).with(owner)).andExpect(status().isNotFound());
    }

    @Test
    void pingIsDeliveredSignedAndLogged() throws Exception {
        long id = create("https://example.com/ok", "[\"PING\"]");
        mockMvc.perform(post(base() + "/" + id + "/ping").with(owner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.signature").value(org.hamcrest.Matchers.startsWith("sha256=")));
        mockMvc.perform(post(base() + "/deliveries/process").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(1))
                .andExpect(jsonPath("$.succeeded").value(1));
        mockMvc.perform(get(base() + "/" + id + "/deliveries").with(owner))
                .andExpect(jsonPath("$[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$[0].attempts").value(1))
                .andExpect(jsonPath("$[0].responseCode").value(200));
    }

    @Test
    void failedDeliveryIsRescheduledWithBackoff() throws Exception {
        long id = create("https://example.com/fail", "[\"PING\"]");
        mockMvc.perform(post(base() + "/" + id + "/ping").with(owner)).andExpect(status().isCreated());
        mockMvc.perform(post(base() + "/deliveries/process").with(owner))
                .andExpect(jsonPath("$.retryScheduled").value(1));
        mockMvc.perform(get(base() + "/" + id + "/deliveries").with(owner))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].attempts").value(1))
                .andExpect(jsonPath("$[0].lastError").value("HTTP 500"))
                .andExpect(jsonPath("$[0].nextAttemptAt").isNotEmpty());
        mockMvc.perform(post(base() + "/deliveries/process").with(owner))
                .andExpect(jsonPath("$.processed").value(0));
    }

    @Test
    void retryOfNonExhaustedDeliveryIs400() throws Exception {
        long id = create("https://example.com/ok", "[\"PING\"]");
        String res = mockMvc.perform(post(base() + "/" + id + "/ping").with(owner))
                .andReturn().getResponse().getContentAsString();
        long deliveryId = objectMapper.readTree(res).get("id").asLong();
        mockMvc.perform(post(base() + "/deliveries/" + deliveryId + "/retry").with(owner))
                .andExpect(status().isBadRequest());
    }

    @Test
    void taskAssignmentQueuesDeliveryForSubscribedWebhook() throws Exception {
        long id = create("https://example.com/ok", "[\"TASK_ASSIGNED\"]");
        create("https://example.com/other", "[\"TASK_OVERDUE\"]");
        Task t = new Task();
        t.setProject(project);
        t.setTitle("T");
        t = taskRepository.save(t);
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/assignee").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"dev@x.com\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get(base() + "/" + id + "/deliveries").with(owner))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].eventType").value("TASK_ASSIGNED"));
        assertEquals(1, deliveryRepository.count());
    }

    @Test
    void deletingProjectRemovesWebhooks() throws Exception {
        long id = create("https://example.com/ok", "[\"PING\"]");
        mockMvc.perform(post(base() + "/" + id + "/ping").with(owner)).andExpect(status().isCreated());
        mockMvc.perform(delete("/api/projects/" + project.getId()).with(boss)).andExpect(status().isNoContent());
        assertEquals(0, subRepository.count());
        assertEquals(0, deliveryRepository.count());
    }
}
