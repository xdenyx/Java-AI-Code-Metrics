package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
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
@WithMockUser(username = "boss", roles = "ADMIN")
class LabelApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private TaskLabelRepository taskLabelRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Project other;
    private Task t1;
    private Task t2;
    private Task t3;
    private long bug;
    private long ui;

    @BeforeEach
    void setUp() throws Exception {
        taskLabelRepository.deleteAll();
        labelRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        project = saveProject("P1");
        other = saveProject("P2");
        t1 = saveTask(project, "One", TaskStatus.TODO);
        t2 = saveTask(project, "Two", TaskStatus.DONE);
        t3 = saveTask(project, "Three", TaskStatus.TODO);
        bug = saveLabel(project, "bug", "#FF0000");
        ui = saveLabel(project, "ui", "#00FF00");
    }

    private long saveLabel(Project p, String name, String color) {
        Label l = new Label();
        l.setProjectId(p.getId());
        l.setName(name);
        l.setColor(color);
        return labelRepository.save(l).getId();
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private Task saveTask(Project p, String title, TaskStatus st) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle(title);
        t.setStatus(st);
        return taskRepository.save(t);
    }

    private String body(String name, String color) {
        return "{\"name\":\"" + name + "\",\"color\":\"" + color + "\"}";
    }

    private long createLabel(Project p, String name, String color) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + p.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body(name, color)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private void attach(Task t, long labelId) throws Exception {
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labelId\":" + labelId + "}"))
                .andExpect(status().isCreated());
    }

    private void tagAll() throws Exception {
        attach(t1, bug);
        attach(t1, ui);
        attach(t2, bug);
    }

    private String search() {
        return "/api/projects/" + project.getId() + "/tasks/search";
    }

    @Test
    void createReturnsNormalizedLabel() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body(" docs ", "#abcdef")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("docs"))
                .andExpect(jsonPath("$.color").value("#ABCDEF"))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createValidationAndConflicts() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body("x", "red")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body("", "#123456")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body("BUG", "#123456")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/projects/99999/labels")
                        .contentType(MediaType.APPLICATION_JSON).content(body("x", "#123456")))
                .andExpect(status().isNotFound());
        createLabel(other, "bug", "#123456");
    }

    @Test
    void listUpdateDelete() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(put("/api/projects/" + project.getId() + "/labels/" + bug)
                        .contentType(MediaType.APPLICATION_JSON).content(body("defect", "#111111")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("defect"));
        mockMvc.perform(put("/api/projects/" + project.getId() + "/labels/" + bug)
                        .contentType(MediaType.APPLICATION_JSON).content(body("ui", "#111111")))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/projects/" + other.getId() + "/labels/" + bug)
                        .contentType(MediaType.APPLICATION_JSON).content(body("z", "#111111")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/projects/" + project.getId() + "/labels/" + ui))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/projects/" + project.getId() + "/labels/" + ui))
                .andExpect(status().isNotFound());
    }

    @Test
    void attachListDetachAndTaskResponse() throws Exception {
        attach(t1, bug);
        mockMvc.perform(get("/api/tasks/" + t1.getId() + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("bug"));
        mockMvc.perform(get("/api/tasks/" + t1.getId()))
                .andExpect(jsonPath("$.labelIds[0]").value(bug));
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/labels/" + bug))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/tasks/" + t1.getId() + "/labels/" + bug))
                .andExpect(status().isNotFound());
    }

    @Test
    void attachErrors() throws Exception {
        attach(t1, bug);
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"labelId\":" + bug + "}"))
                .andExpect(status().isConflict());
        long foreign = createLabel(other, "foreign", "#123456");
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"labelId\":" + foreign + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + t1.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"labelId\":99999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/tasks/99999/labels")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"labelId\":" + bug + "}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchOrMode() throws Exception {
        tagAll();
        mockMvc.perform(get(search()).param("labels", bug + "," + ui))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get(search()).param("labels", bug + "," + ui).param("labelMode", "or"))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void searchAndMode() throws Exception {
        tagAll();
        mockMvc.perform(get(search()).param("labels", bug + "," + ui).param("labelMode", "AND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("One"));
    }

    @Test
    void searchCombinesWithOtherFiltersAndEmptyResult() throws Exception {
        tagAll();
        mockMvc.perform(get(search()).param("labels", String.valueOf(bug)).param("status", "DONE"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Two"));
        mockMvc.perform(get(search()).param("labels", String.valueOf(ui)).param("status", "DONE"))
                .andExpect(jsonPath("$.content", hasSize(0)));
        mockMvc.perform(get(search()))
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    @Test
    void searchErrors() throws Exception {
        mockMvc.perform(get(search()).param("labels", String.valueOf(bug)).param("labelMode", "XOR"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(search()).param("labels", "abc"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(search()).param("labels", "99999"))
                .andExpect(status().isNotFound());
        long foreign = createLabel(other, "foreign", "#123456");
        mockMvc.perform(get(search()).param("labels", String.valueOf(foreign)))
                .andExpect(status().isNotFound());
    }

    @Test
    void statsCountTotalAndOpen() throws Exception {
        tagAll();
        createLabel(project, "unused", "#222222");
        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].name").value("bug"))
                .andExpect(jsonPath("$[0].taskCount").value(2))
                .andExpect(jsonPath("$[0].openTaskCount").value(1))
                .andExpect(jsonPath("$[1].name").value("ui"))
                .andExpect(jsonPath("$[1].taskCount").value(1))
                .andExpect(jsonPath("$[2].name").value("unused"))
                .andExpect(jsonPath("$[2].taskCount").value(0));
        mockMvc.perform(get("/api/projects/99999/labels/stats")).andExpect(status().isNotFound());
    }

    @Test
    void deletingLabelOrTaskRemovesLinks() throws Exception {
        tagAll();
        mockMvc.perform(delete("/api/projects/" + project.getId() + "/labels/" + ui))
                .andExpect(status().isNoContent());
        assertEquals(2, taskLabelRepository.count());
        mockMvc.perform(delete("/api/tasks/" + t2.getId())).andExpect(status().isNoContent());
        assertEquals(1, taskLabelRepository.count());
        mockMvc.perform(delete("/api/projects/" + project.getId())).andExpect(status().isNoContent());
        assertEquals(0, taskLabelRepository.count());
        assertEquals(0, labelRepository.findByProjectIdOrderByIdAsc(project.getId()).size());
    }

    @Test
    void nonMemberIsForbidden() throws Exception {
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels")
                        .with(user("outsider").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + t1.getId() + "/labels")
                        .with(user("outsider").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(search()).param("labels", String.valueOf(bug))
                        .with(user("outsider").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels")
                        .with(user("owner").roles("MEMBER")))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/tasks/" + t1.getId() + "/labels"))
                .andExpect(status().isUnauthorized());
    }
}
