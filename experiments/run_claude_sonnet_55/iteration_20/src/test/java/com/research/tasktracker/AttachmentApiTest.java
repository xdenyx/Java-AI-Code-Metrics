package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AttachmentApiTest {

    private static final String SUM = "b".repeat(64);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Task t1;
    private Task t2;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor mallory = user("mallory").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
        t1 = newTask("T1");
        t2 = newTask("T2");
    }

    private Task newTask(String title) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle(title);
        return taskRepository.save(t);
    }

    private String body(String name, long size) {
        return "{\"filename\":\"" + name + "\",\"size\":" + size
                + ",\"mimeType\":\"image/png\",\"checksum\":\"" + SUM + "\"}";
    }

    private long add(Task t, String name, long size, RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/tasks/" + t.getId() + "/attachments").with(who)
                        .contentType(MediaType.APPLICATION_JSON).content(body(name, size)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void createReturnsMetadata() throws Exception {
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/attachments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("pic.png", 2048)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.filename").value("pic.png"))
                .andExpect(jsonPath("$.size").value(2048))
                .andExpect(jsonPath("$.mimeType").value("image/png"))
                .andExpect(jsonPath("$.checksum").value(SUM))
                .andExpect(jsonPath("$.uploader").value("alice"))
                .andExpect(jsonPath("$.taskId").value(t1.getId()));
    }

    @Test
    void listReturnsAttachments() throws Exception {
        add(t1, "a.png", 1, alice);
        add(t1, "b.png", 1, alice);
        mockMvc.perform(get("/api/tasks/" + t1.getId() + "/attachments").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void invalidInputIs400() throws Exception {
        String[] bodies = {
                body("", 1), body("a.png", 0), body("a.png", -5), body("a/b.png", 1),
                "{\"filename\":\"a\",\"size\":1,\"mimeType\":\"bad\",\"checksum\":\"" + SUM + "\"}",
                "{\"filename\":\"a\",\"size\":1,\"mimeType\":\"a/b\",\"checksum\":\"short\"}",
                "{\"filename\":\"a\"}"};
        for (String b : bodies) {
            mockMvc.perform(post("/api/tasks/" + t1.getId() + "/attachments").with(alice)
                            .contentType(MediaType.APPLICATION_JSON).content(b))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(0, attachmentRepository.count());
    }

    @Test
    void missingTaskIs404() throws Exception {
        mockMvc.perform(post("/api/tasks/99999/attachments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("a.png", 1)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/attachments").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/attachments/usage").with(alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void perTaskLimitOfTenFiles() throws Exception {
        for (int i = 0; i < 10; i++) {
            add(t1, "f" + i + ".png", 1, alice);
        }
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/attachments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("extra.png", 1)))
                .andExpect(status().isPayloadTooLarge());
        add(t2, "other.png", 1, alice);
        assertEquals(11, attachmentRepository.count());
    }

    @Test
    void perProjectLimitOf50Mb() throws Exception {
        long mb30 = 30L * 1024 * 1024;
        add(t1, "one.bin", mb30, alice);
        mockMvc.perform(post("/api/tasks/" + t2.getId() + "/attachments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("two.bin", mb30)))
                .andExpect(status().isPayloadTooLarge());
        add(t2, "fits.bin", 20L * 1024 * 1024, alice);
        mockMvc.perform(post("/api/tasks/" + t2.getId() + "/attachments").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("one-more.bin", 1)))
                .andExpect(status().isPayloadTooLarge());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/attachments/usage").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usedBytes").value(50L * 1024 * 1024))
                .andExpect(jsonPath("$.remainingBytes").value(0))
                .andExpect(jsonPath("$.fileCount").value(2));
    }

    @Test
    void deletingFreesQuotaAndEnforcesOwnership() throws Exception {
        long id = add(t1, "a.bin", 50L * 1024 * 1024, alice);
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/attachments/" + id).with(mallory))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/tasks/" + t2.getId() + "/attachments/" + id).with(alice))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/attachments/" + id).with(alice))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/attachments/" + id).with(alice))
                .andExpect(status().isNotFound());
        long id2 = add(t1, "b.bin", 10, alice);
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/attachments/" + id2).with(boss))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingTaskRemovesAttachments() throws Exception {
        add(t1, "a.png", 5, alice);
        mockMvc.perform(delete("/api/tasks/" + t1.getId()).with(alice)).andExpect(status().isNoContent());
        assertEquals(0, attachmentRepository.count());
    }

    @Test
    void nonMemberIsForbidden() throws Exception {
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/attachments").with(mallory)
                        .contentType(MediaType.APPLICATION_JSON).content(body("a.png", 1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/attachments/usage").with(mallory))
                .andExpect(status().isForbidden());
        add(t1, "ok.png", 1, user("owner").roles("MEMBER"));
    }

    @Test
    @WithAnonymousUser
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/tasks/" + t1.getId() + "/attachments"))
                .andExpect(status().isUnauthorized());
    }
}
