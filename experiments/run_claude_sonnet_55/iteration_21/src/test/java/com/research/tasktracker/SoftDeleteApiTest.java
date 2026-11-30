package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SoftDeleteApiTest {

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
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Project other;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor mallory = user("mallory").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        memberRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        project = saveProject("P1");
        other = saveProject("P2");
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private Task task(String title) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle(title);
        return taskRepository.save(t);
    }

    private long comment(Task t, RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/tasks/" + t.getId() + "/comments").with(who)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void archivedTaskIsHiddenEverywhereByDefault() throws Exception {
        Task a = task("A");
        task("B");
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/archive").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").isNotEmpty());
        mockMvc.perform(get("/api/tasks/" + a.getId()).with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks").with(alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks/search").with(alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/archive").with(alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void includeDeletedIsAdminOnly() throws Exception {
        Task a = task("A");
        task("B");
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/archive").with(alice)).andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks").param("includeDeleted", "true")
                        .with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks/search")
                        .param("includeDeleted", "true").with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(2)));
        mockMvc.perform(get("/api/tasks/" + a.getId()).param("includeDeleted", "true").with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$.deletedAt").isNotEmpty());
        mockMvc.perform(get("/api/tasks/" + a.getId()).param("includeDeleted", "true").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks").param("includeDeleted", "true")
                        .with(alice))
                .andExpect(status().isForbidden());
    }

    @Test
    void restoreTaskRules() throws Exception {
        Task a = task("A");
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/restore").with(boss))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/archive").with(alice)).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/restore").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/restore").with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$.deletedAt").doesNotExist());
        mockMvc.perform(get("/api/tasks/" + a.getId()).with(alice)).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/99999/restore").with(boss)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/restore")).andExpect(status().isUnauthorized());
    }

    @Test
    void archivedProjectHidesItselfAndItsTasksUntilRestored() throws Exception {
        Task a = task("A");
        mockMvc.perform(post("/api/projects/" + project.getId() + "/archive").with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$.deletedAt").isNotEmpty());
        mockMvc.perform(get("/api/projects/" + project.getId()).with(boss)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects").with(boss)).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/projects").param("includeDeleted", "true").with(boss))
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/projects").param("includeDeleted", "true").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + a.getId()).with(boss)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"N\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore").with(boss))
                .andExpect(status().isOk()).andExpect(jsonPath("$.deletedAt").doesNotExist());
        mockMvc.perform(get("/api/projects/" + project.getId()).with(boss)).andExpect(status().isOk());
        mockMvc.perform(get("/api/tasks/" + a.getId()).with(boss)).andExpect(status().isOk());
    }

    @Test
    void projectArchiveAndRestorePermissions() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/archive").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore").with(boss))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/99999/archive").with(boss)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/archive").with(boss))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/archive").with(boss))
                .andExpect(status().isNotFound());
    }

    @Test
    void commentSoftDeleteAndRestore() throws Exception {
        Task t = task("A");
        long id = comment(t, alice);
        mockMvc.perform(post("/api/comments/" + id + "/archive").with(mallory))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/comments/" + id + "/archive").with(alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.deletedAt").isNotEmpty());
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/comments").with(alice))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/comments").param("includeDeleted", "true").with(boss))
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/comments").param("includeDeleted", "true").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/comments/" + id).with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"edit\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/comments/" + id + "/restore").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/comments/" + id + "/restore").with(boss))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/comments").with(alice))
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(post("/api/comments/" + id + "/restore").with(boss))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotRestoreCommentOrTaskWhileParentIsDeleted() throws Exception {
        Task t = task("A");
        long id = comment(t, alice);
        mockMvc.perform(post("/api/comments/" + id + "/archive").with(alice)).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/archive").with(alice)).andExpect(status().isOk());
        mockMvc.perform(post("/api/comments/" + id + "/restore").with(boss))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/archive").with(boss))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/restore").with(boss))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore").with(boss))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/restore").with(boss)).andExpect(status().isOk());
        mockMvc.perform(post("/api/comments/" + id + "/restore").with(boss)).andExpect(status().isOk());
    }

    @Test
    void commentingOnArchivedTaskIs404() throws Exception {
        Task t = task("A");
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/archive").with(alice)).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/comments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}"))
                .andExpect(status().isNotFound());
    }
}
