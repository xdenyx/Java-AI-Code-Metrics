package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectTransferApiTest {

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
    private LabelRepository labelRepository;

    @Autowired
    private TaskLabelRepository taskLabelRepository;

    @Autowired
    private TaskDependencyRepository dependencyRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private final RequestPostProcessor boss = user("boss").roles("ADMIN");
    private final RequestPostProcessor alice = user("alice").roles("MEMBER");

    @BeforeEach
    void setUp() {
        commentRepository.deleteAll();
        taskLabelRepository.deleteAll();
        labelRepository.deleteAll();
        dependencyRepository.deleteAll();
        taskRepository.deleteAll();
        sprintRepository.deleteAll();
        memberRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
    }

    private String snapshot(String name) {
        return "{\"version\":1,\"name\":\"" + name + "\",\"description\":\"d\","
                + "\"sprints\":[{\"ref\":\"s1\",\"name\":\"Sprint 1\",\"status\":\"ACTIVE\","
                + "\"startDate\":\"2030-01-01\",\"endDate\":\"2030-01-14\"}],"
                + "\"labels\":[{\"name\":\"bug\",\"color\":\"#FF0000\"}],"
                + "\"tasks\":[{\"ref\":\"a\",\"title\":\"Parent\",\"status\":\"IN_PROGRESS\",\"priority\":\"HIGH\","
                + "\"sprintRef\":\"s1\",\"labels\":[\"bug\"],"
                + "\"comments\":[{\"author\":\"zed\",\"text\":\"hello\"}]},"
                + "{\"ref\":\"b\",\"title\":\"Child\",\"parentRef\":\"a\",\"blockedByRefs\":[\"a\"]}]}";
    }

    private ResultActions doImport(String body, String strategy, RequestPostProcessor who) throws Exception {
        String url = "/api/projects/import" + (strategy == null ? "" : "?strategy=" + strategy);
        return mockMvc.perform(MockMvcRequestBuilders.post(url).with(who)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void importCreatesNestedProject() throws Exception {
        doImport(snapshot("Alpha"), "DUPLICATE", boss)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("CREATED"))
                .andExpect(jsonPath("$.tasks").value(2))
                .andExpect(jsonPath("$.sprints").value(1))
                .andExpect(jsonPath("$.labels").value(1))
                .andExpect(jsonPath("$.comments").value(1));
        assertEquals(1, projectRepository.count());
        assertEquals(2, taskRepository.count());
        assertEquals(1, commentRepository.count());
        assertEquals(1, taskLabelRepository.count());
        assertEquals(1, dependencyRepository.count());
        assertEquals(1, memberRepository.count());
        boolean childHasParent = false;
        for (Task t : taskRepository.findAll()) {
            if ("Child".equals(t.getTitle()) && t.getParentId() != null) {
                childHasParent = true;
            }
            if ("Parent".equals(t.getTitle())) {
                assertEquals(TaskStatus.IN_PROGRESS, t.getStatus());
            }
        }
        assertEquals(true, childHasParent);
    }

    @Test
    void skipLeavesExistingProjectUntouched() throws Exception {
        doImport(snapshot("Alpha"), "SKIP", boss).andExpect(jsonPath("$.outcome").value("CREATED"));
        doImport(snapshot("alpha"), null, boss)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SKIPPED"))
                .andExpect(jsonPath("$.tasks").value(0));
        assertEquals(1, projectRepository.count());
        assertEquals(2, taskRepository.count());
    }

    @Test
    void overwriteReplacesContents() throws Exception {
        String first = doImport(snapshot("Alpha"), "SKIP", boss).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(first).get("projectId").asLong();
        String replacement = "{\"version\":1,\"name\":\"Alpha\",\"description\":\"new\","
                + "\"tasks\":[{\"ref\":\"x\",\"title\":\"Only\"}]}";
        doImport(replacement, "OVERWRITE", boss)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("OVERWRITTEN"))
                .andExpect(jsonPath("$.projectId").value(id))
                .andExpect(jsonPath("$.tasks").value(1));
        assertEquals(1, projectRepository.count());
        assertEquals(1, taskRepository.count());
        assertEquals(0, sprintRepository.count());
        assertEquals(0, labelRepository.count());
        assertEquals(0, commentRepository.count());
        assertEquals(0, dependencyRepository.count());
        assertEquals("new", projectRepository.findById(id).orElseThrow().getDescription());
    }

    @Test
    void overwriteWithoutExistingCreates() throws Exception {
        doImport(snapshot("Fresh"), "OVERWRITE", boss)
                .andExpect(jsonPath("$.outcome").value("CREATED"));
    }

    @Test
    void duplicateCreatesRenamedCopy() throws Exception {
        doImport(snapshot("Alpha"), "DUPLICATE", boss).andExpect(status().isOk());
        doImport(snapshot("Alpha"), "DUPLICATE", boss)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("CREATED"))
                .andExpect(jsonPath("$.projectName").value("Alpha (copy)"));
        assertEquals(2, projectRepository.count());
        assertEquals(4, taskRepository.count());
    }

    @Test
    void invalidSnapshotsAre400AndCreateNothing() throws Exception {
        String[] bad = {
                "{\"version\":2,\"name\":\"X\"}",
                "{\"name\":\"X\"}",
                "{\"version\":1,\"name\":\" \"}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\",\"labels\":[\"nope\"]}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\",\"parentRef\":\"zzz\"}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\"},{\"ref\":\"a\",\"title\":\"U\"}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\",\"parentRef\":\"b\"},"
                        + "{\"ref\":\"b\",\"title\":\"U\",\"parentRef\":\"a\"}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\",\"blockedByRefs\":[\"a\"]}]}",
                "{\"version\":1,\"name\":\"X\",\"labels\":[{\"name\":\"l\",\"color\":\"red\"}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\" \"}]}",
                "{\"version\":1,\"name\":\"X\",\"tasks\":[{\"ref\":\"a\",\"title\":\"T\",\"status\":\"FLYING\"}]}",
                "not json"};
        for (String b : bad) {
            doImport(b, "DUPLICATE", boss).andExpect(status().isBadRequest());
        }
        assertEquals(0, projectRepository.count());
        assertEquals(0, taskRepository.count());
    }

    @Test
    void unknownStrategyIs400() throws Exception {
        doImport(snapshot("Alpha"), "MERGE", boss).andExpect(status().isBadRequest());
    }

    @Test
    void memberCannotImportAndAnonymousIs401() throws Exception {
        doImport(snapshot("Alpha"), "SKIP", alice).andExpect(status().isForbidden());
        assertEquals(0, projectRepository.count());
        mockMvc.perform(MockMvcRequestBuilders.post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON).content(snapshot("Alpha")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exportReturnsNestedSnapshot() throws Exception {
        String res = doImport(snapshot("Alpha"), "SKIP", boss).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(res).get("projectId").asLong();
        mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/" + id + "/export").with(boss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.name").value("Alpha"))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.labels", hasSize(1)))
                .andExpect(jsonPath("$.tasks", hasSize(2)))
                .andExpect(jsonPath("$.tasks[0].comments[0].text").value("hello"))
                .andExpect(jsonPath("$.tasks[0].labels[0]").value("bug"))
                .andExpect(jsonPath("$.tasks[1].parentRef").value(
                        objectMapper.readTree(mockMvc.perform(MockMvcRequestBuilders
                                .get("/api/projects/" + id + "/export").with(boss))
                                .andReturn().getResponse().getContentAsString())
                                .get("tasks").get(0).get("ref").asText()));
    }

    @Test
    void exportThenImportRoundTrips() throws Exception {
        String res = doImport(snapshot("Alpha"), "SKIP", boss).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(res).get("projectId").asLong();
        String exported = mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/" + id + "/export").with(boss))
                .andReturn().getResponse().getContentAsString();
        doImport(exported, "DUPLICATE", boss)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectName").value("Alpha (copy)"))
                .andExpect(jsonPath("$.tasks").value(2))
                .andExpect(jsonPath("$.comments").value(1));
        assertEquals(4, taskRepository.count());
    }

    @Test
    void exportErrors() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/99999/export").with(boss))
                .andExpect(status().isNotFound());
        Project p = new Project();
        p.setName("Closed");
        p = projectRepository.save(p);
        memberRepository.save(new ProjectMember(p.getId(), "owner", ProjectRole.OWNER));
        mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/" + p.getId() + "/export").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/" + p.getId() + "/export")
                        .with(user("owner").roles("MEMBER")))
                .andExpect(status().isOk());
        mockMvc.perform(MockMvcRequestBuilders.get("/api/projects/" + p.getId() + "/export"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void portfolioReportRespectsMembership() throws Exception {
        Project open = new Project();
        open.setName("Open");
        open = projectRepository.save(open);
        Project closed = new Project();
        closed.setName("Closed");
        closed = projectRepository.save(closed);
        memberRepository.save(new ProjectMember(closed.getId(), "owner", ProjectRole.OWNER));
        saveTask(open, TaskStatus.DONE, null);
        saveTask(open, TaskStatus.TODO, LocalDate.now().minusDays(2));
        saveTask(open, TaskStatus.TODO, null);
        saveTask(closed, TaskStatus.TODO, null);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/portfolio/report").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectCount").value(1))
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.doneTasks").value(1))
                .andExpect(jsonPath("$.openTasks").value(2))
                .andExpect(jsonPath("$.overdueTasks").value(1))
                .andExpect(jsonPath("$.completionRate").value(0.33))
                .andExpect(jsonPath("$.projects[0].name").value("Open"));
        mockMvc.perform(MockMvcRequestBuilders.get("/api/portfolio/report").with(boss))
                .andExpect(jsonPath("$.projectCount").value(2))
                .andExpect(jsonPath("$.totalTasks").value(4))
                .andExpect(jsonPath("$.projects[0].name").value("Closed"));
        mockMvc.perform(MockMvcRequestBuilders.get("/api/portfolio/report"))
                .andExpect(status().isUnauthorized());
    }

    private void saveTask(Project p, TaskStatus st, LocalDate due) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle("T");
        t.setStatus(st);
        t.setDueDate(due);
        taskRepository.save(t);
    }
}
