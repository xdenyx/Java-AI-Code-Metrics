package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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
class SprintApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Project other;

    @BeforeEach
    void setUp() {
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        sprintRepository.deleteAll();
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

    private Task saveTask(Project p, String title, TaskStatus status) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle(title);
        t.setStatus(status);
        return taskRepository.save(t);
    }

    private String body(String name, String start, String end) {
        return "{\"name\":\"" + name + "\",\"startDate\":\"" + start + "\",\"endDate\":\"" + end + "\"}";
    }

    private long createSprint(Project p, String name) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + p.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, "2030-01-01", "2030-01-14")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private String base(Project p, long sprintId) {
        return "/api/projects/" + p.getId() + "/sprints/" + sprintId;
    }

    private void assign(Task t, Long sprintId) throws Exception {
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":" + sprintId + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void createSprintReturnsPlanned() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Sprint 1", "2030-01-01", "2030-01-14")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.name").value("Sprint 1"))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createValidationErrors() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("", "2030-01-01", "2030-01-14")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"S\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("S", "2030-02-01", "2030-01-01")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/99999/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("S", "2030-01-01", "2030-01-14")))
                .andExpect(status().isNotFound());
    }

    @Test
    void listGetUpdate() throws Exception {
        long id = createSprint(project, "A");
        createSprint(project, "B");
        createSprint(other, "C");
        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get(base(project, id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("A"));
        mockMvc.perform(put(base(project, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Renamed", "2030-03-01", "2030-03-10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.startDate").value("2030-03-01"));
        mockMvc.perform(get(base(other, id))).andExpect(status().isNotFound());
        mockMvc.perform(get(base(project, 99999))).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneActiveSprintPerProject() throws Exception {
        long a = createSprint(project, "A");
        long b = createSprint(project, "B");
        long c = createSprint(other, "C");
        mockMvc.perform(post(base(project, a) + "/start"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(post(base(project, b) + "/start")).andExpect(status().isConflict());
        mockMvc.perform(post(base(project, a) + "/start")).andExpect(status().isBadRequest());
        mockMvc.perform(post(base(other, c) + "/start")).andExpect(status().isOk());
        mockMvc.perform(post(base(project, a) + "/complete")).andExpect(status().isOk());
        mockMvc.perform(post(base(project, b) + "/start")).andExpect(status().isOk());
    }

    @Test
    void completeMovesUnfinishedToBacklogAndKeepsDone() throws Exception {
        long s = createSprint(project, "A");
        Task open = saveTask(project, "Open", TaskStatus.IN_PROGRESS);
        Task done = saveTask(project, "Done", TaskStatus.DONE);
        assign(open, s);
        assign(done, s);
        mockMvc.perform(post(base(project, s) + "/start")).andExpect(status().isOk());
        mockMvc.perform(post(base(project, s) + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.movedToBacklog").value(1));
        assertNull(taskRepository.findById(open.getId()).orElseThrow().getSprintId());
        assertEquals(s, taskRepository.findById(done.getId()).orElseThrow().getSprintId().longValue());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/backlog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Open"));
        mockMvc.perform(get(base(project, s) + "/tasks"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Done"));
    }

    @Test
    void completeRequiresActiveAndCompletedCannotChange() throws Exception {
        long s = createSprint(project, "A");
        mockMvc.perform(post(base(project, s) + "/complete")).andExpect(status().isBadRequest());
        mockMvc.perform(post(base(project, s) + "/start")).andExpect(status().isOk());
        mockMvc.perform(post(base(project, s) + "/complete")).andExpect(status().isOk());
        mockMvc.perform(put(base(project, s)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("X", "2030-01-01", "2030-01-02")))
                .andExpect(status().isBadRequest());
        Task t = saveTask(project, "T", TaskStatus.TODO);
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":" + s + "}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assignTaskRules() throws Exception {
        long s = createSprint(project, "A");
        long foreign = createSprint(other, "F");
        Task t = saveTask(project, "T", TaskStatus.TODO);
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":" + s + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(s));
        mockMvc.perform(get("/api/tasks/" + t.getId()))
                .andExpect(jsonPath("$.sprintId").value(s));
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":" + foreign + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":99999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/tasks/99999/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sprintId\":" + s + "}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").doesNotExist());
    }

    @Test
    void deleteRules() throws Exception {
        long s = createSprint(project, "A");
        Task t = saveTask(project, "T", TaskStatus.TODO);
        assign(t, s);
        mockMvc.perform(post(base(project, s) + "/start")).andExpect(status().isOk());
        mockMvc.perform(delete(base(project, s))).andExpect(status().isBadRequest());
        mockMvc.perform(post(base(project, s) + "/complete")).andExpect(status().isOk());
        long s2 = createSprint(project, "B");
        Task t2 = saveTask(project, "T2", TaskStatus.TODO);
        assign(t2, s2);
        mockMvc.perform(delete(base(project, s2))).andExpect(status().isNoContent());
        assertNull(taskRepository.findById(t2.getId()).orElseThrow().getSprintId());
        mockMvc.perform(delete(base(project, s2))).andExpect(status().isNotFound());
    }

    @Test
    void deletingProjectRemovesSprints() throws Exception {
        createSprint(project, "A");
        mockMvc.perform(delete("/api/projects/" + project.getId())).andExpect(status().isNoContent());
        assertEquals(0, sprintRepository.findByProjectIdOrderByIdAsc(project.getId()).size());
    }

    @Test
    void nonMemberIsForbidden() throws Exception {
        long s = createSprint(project, "A");
        Task t = saveTask(project, "T", TaskStatus.TODO);
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints")
                        .with(user("outsider").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(base(project, s) + "/start").with(user("outsider").roles("MEMBER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/sprint").with(user("outsider").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints")
                        .with(user("owner").roles("MEMBER")))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/backlog"))
                .andExpect(status().isUnauthorized());
    }
}
