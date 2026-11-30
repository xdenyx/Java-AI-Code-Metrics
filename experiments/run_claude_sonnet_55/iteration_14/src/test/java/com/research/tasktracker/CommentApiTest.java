package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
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
class CommentApiTest {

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
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Task task;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor mallory = user("mallory").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        p = projectRepository.save(p);
        Task t = new Task();
        t.setProject(p);
        t.setTitle("Task");
        task = taskRepository.save(t);
        saveUser("bobby");
        saveUser("alice");
    }

    private void saveUser(String name) {
        User u = new User();
        u.setUsername(name);
        u.setPasswordHash("x");
        u.setRole(Role.MEMBER);
        userRepository.save(u);
    }

    private String json(String text) {
        return "{\"text\":\"" + text + "\"}";
    }

    private long create(String text, RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .with(who).contentType(MediaType.APPLICATION_JSON).content(json(text)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void createReturnsCommentWithAuthorAndMentions() throws Exception {
        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(json("hello @bobby")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author").value("alice"))
                .andExpect(jsonPath("$.taskId").value(task.getId()))
                .andExpect(jsonPath("$.mentions[0]").value("bobby"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void mentionCreatesNotificationForExistingUserOnly() throws Exception {
        create("ping @bobby and @nobody1 and @alice", alice);
        assertEquals(1, notificationRepository.count());
        mockMvc.perform(get("/api/notifications/mentions").with(alice).param("username", "bobby"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value(NotificationType.MENTION.name()))
                .andExpect(jsonPath("$[0].taskId").value(task.getId()))
                .andExpect(jsonPath("$[0].read").value(false));
    }

    @Test
    void mentionsEndpointRequiresUsername() throws Exception {
        mockMvc.perform(get("/api/notifications/mentions").with(alice).param("username", " "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsCommentsOfTask() throws Exception {
        create("one", alice);
        create("two", alice);
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].text").value("one"));
    }

    @Test
    void blankTextIs400() throws Exception {
        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .with(alice).contentType(MediaType.APPLICATION_JSON).content(json("   ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingTaskIs404() throws Exception {
        mockMvc.perform(post("/api/tasks/99999/comments")
                        .with(alice).contentType(MediaType.APPLICATION_JSON).content(json("x")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/comments").with(alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void authorCanEditAndNewMentionsNotify() throws Exception {
        long id = create("hi @bobby", alice);
        assertEquals(1, notificationRepository.count());
        mockMvc.perform(put("/api/comments/" + id)
                        .with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(json("hi @bobby edited")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("hi @bobby edited"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        assertEquals(1, notificationRepository.count());
    }

    @Test
    void editAddingExistingUserMentionNotifiesThem() throws Exception {
        long id = create("plain", alice);
        assertEquals(0, notificationRepository.count());
        mockMvc.perform(put("/api/comments/" + id)
                        .with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(json("now @bobby")))
                .andExpect(status().isOk());
        assertEquals(1, notificationRepository.count());
    }

    @Test
    void nonAuthorCannotEditEvenAdmin() throws Exception {
        long id = create("mine", alice);
        mockMvc.perform(put("/api/comments/" + id)
                        .with(mallory).contentType(MediaType.APPLICATION_JSON).content(json("hack")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/comments/" + id)
                        .with(boss).contentType(MediaType.APPLICATION_JSON).content(json("hack")))
                .andExpect(status().isForbidden());
    }

    @Test
    void editMissingCommentIs404() throws Exception {
        mockMvc.perform(put("/api/comments/99999")
                        .with(alice).contentType(MediaType.APPLICATION_JSON).content(json("x")))
                .andExpect(status().isNotFound());
    }

    @Test
    void editWithBlankTextIs400() throws Exception {
        long id = create("mine", alice);
        mockMvc.perform(put("/api/comments/" + id)
                        .with(alice).contentType(MediaType.APPLICATION_JSON).content(json("")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authorCanDelete() throws Exception {
        long id = create("bye", alice);
        mockMvc.perform(delete("/api/comments/" + id).with(alice))
                .andExpect(status().isNoContent());
        assertEquals(0, commentRepository.count());
    }

    @Test
    void adminCanDeleteOthersComment() throws Exception {
        long id = create("bye", alice);
        mockMvc.perform(delete("/api/comments/" + id).with(boss))
                .andExpect(status().isNoContent());
    }

    @Test
    void otherMemberCannotDelete() throws Exception {
        long id = create("keep", alice);
        mockMvc.perform(delete("/api/comments/" + id).with(mallory))
                .andExpect(status().isForbidden());
        assertEquals(1, commentRepository.count());
    }

    @Test
    void deleteMissingIs404() throws Exception {
        mockMvc.perform(delete("/api/comments/99999").with(alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticatedIs401() throws Exception {
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletingTaskRemovesItsComments() throws Exception {
        create("c", alice);
        mockMvc.perform(delete("/api/tasks/" + task.getId()).with(alice))
                .andExpect(status().isNoContent());
        assertEquals(0, commentRepository.count());
    }
}
