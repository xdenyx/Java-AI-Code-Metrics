package com.research.tasktracker;

import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskLabel;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskStatusTransitionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BulkApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskStatusTransitionRepository transitionRepository;

    @Autowired
    private TaskLabelRepository taskLabelRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Project other;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        transitionRepository.deleteAll();
        taskLabelRepository.deleteAll();
        labelRepository.deleteAll();
        notificationRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        project = saveProject("P");
        other = saveProject("O");
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private Task task(Project p, TaskStatus st) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle("T");
        t.setStatus(st);
        return taskRepository.save(t);
    }

    private Label label(Project p, String name) {
        Label l = new Label();
        l.setProjectId(p.getId());
        l.setName(name);
        l.setColor("#112233");
        return labelRepository.save(l);
    }

    private String ids(Task... ts) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ts.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(ts[i].getId());
        }
        return sb.append("]").toString();
    }

    private ResultActions post(String path, String body, RequestPostProcessor who) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/projects/" + project.getId() + "/bulk/" + path).with(who)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private TaskStatus statusOf(Task t) {
        return taskRepository.findById(t.getId()).orElseThrow().getStatus();
    }

    @Test
    void bestEffortStatusPartialSuccess() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task b = task(project, TaskStatus.BACKLOG);
        Task c = task(project, TaskStatus.TODO);
        post("status", "{\"taskIds\":" + ids(a, b, c) + ",\"status\":\"IN_PROGRESS\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("BEST_EFFORT"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.succeeded").value(2))
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.results[1].success").value(false))
                .andExpect(jsonPath("$.results[1].error").isNotEmpty())
                .andExpect(jsonPath("$.results[0].success").value(true));
        assertEquals(TaskStatus.IN_PROGRESS, statusOf(a));
        assertEquals(TaskStatus.BACKLOG, statusOf(b));
        assertEquals(TaskStatus.IN_PROGRESS, statusOf(c));
    }

    @Test
    void transactionalStatusRollsBackOnFailure() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task b = task(project, TaskStatus.BACKLOG);
        post("status", "{\"taskIds\":" + ids(a, b) + ",\"status\":\"IN_PROGRESS\",\"mode\":\"TRANSACTIONAL\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false))
                .andExpect(jsonPath("$.succeeded").value(0))
                .andExpect(jsonPath("$.failed").value(2));
        assertEquals(TaskStatus.TODO, statusOf(a));
        assertEquals(0, transitionRepository.count());
    }

    @Test
    void transactionalStatusAppliesWhenAllValid() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task b = task(project, TaskStatus.TODO);
        post("status", "{\"taskIds\":" + ids(a, b) + ",\"status\":\"IN_PROGRESS\",\"mode\":\"TRANSACTIONAL\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.succeeded").value(2));
        assertEquals(TaskStatus.IN_PROGRESS, statusOf(a));
        assertEquals(2, transitionRepository.count());
    }

    @Test
    void adminOnlyTransitionFailsPerItemForMemberButWorksForAdmin() throws Exception {
        Task a = task(project, TaskStatus.IN_PROGRESS);
        String body = "{\"taskIds\":" + ids(a) + ",\"status\":\"DONE\",\"comment\":\"force\"}";
        post("status", body, alice).andExpect(status().isOk())
                .andExpect(jsonPath("$.failed").value(1));
        assertEquals(TaskStatus.IN_PROGRESS, statusOf(a));
        post("status", body, boss).andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(1));
        assertEquals(TaskStatus.DONE, statusOf(a));
    }

    @Test
    void foreignAndMissingTasksAreReportedAsErrors() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task foreign = task(other, TaskStatus.TODO);
        post("status", "{\"taskIds\":[" + a.getId() + "," + foreign.getId() + ",999999],\"status\":\"IN_PROGRESS\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(1))
                .andExpect(jsonPath("$.results[1].success").value(false))
                .andExpect(jsonPath("$.results[2].success").value(false));
        assertEquals(TaskStatus.TODO, statusOf(foreign));
    }

    @Test
    void validationErrorsAre400() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        post("status", "{\"taskIds\":[],\"status\":\"TODO\"}", alice).andExpect(status().isBadRequest());
        post("status", "{\"taskIds\":" + ids(a) + "}", alice).andExpect(status().isBadRequest());
        post("status", "{\"taskIds\":" + ids(a) + ",\"status\":\"TODO\",\"mode\":\"SOMETIMES\"}", alice)
                .andExpect(status().isBadRequest());
        StringBuilder sb = new StringBuilder("[");
        for (int i = 1; i <= 101; i++) {
            sb.append(i).append(i < 101 ? "," : "");
        }
        sb.append("]");
        post("status", "{\"taskIds\":" + sb + ",\"status\":\"TODO\"}", alice).andExpect(status().isBadRequest());
        post("assignee", "{\"taskIds\":" + ids(a) + ",\"email\":\"bad\"}", alice).andExpect(status().isBadRequest());
        post("labels", "{\"taskIds\":" + ids(a) + "}", alice).andExpect(status().isBadRequest());
    }

    @Test
    void bulkAssign() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task b = task(project, TaskStatus.TODO);
        Task foreign = task(other, TaskStatus.TODO);
        post("assignee", "{\"taskIds\":" + ids(a, b, foreign) + ",\"email\":\"dev@x.com\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(2))
                .andExpect(jsonPath("$.failed").value(1));
        assertEquals("dev@x.com", taskRepository.findById(a.getId()).orElseThrow().getAssigneeEmail());
        assertEquals(null, taskRepository.findById(foreign.getId()).orElseThrow().getAssigneeEmail());
    }

    @Test
    void transactionalAssignWithForeignTaskChangesNothing() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task foreign = task(other, TaskStatus.TODO);
        post("assignee", "{\"taskIds\":" + ids(a, foreign) + ",\"email\":\"dev@x.com\",\"mode\":\"TRANSACTIONAL\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false));
        assertEquals(null, taskRepository.findById(a.getId()).orElseThrow().getAssigneeEmail());
    }

    @Test
    void bulkLabelBestEffortAndTransactional() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        Task b = task(project, TaskStatus.TODO);
        Label l = label(project, "bug");
        taskLabelRepository.save(new TaskLabel(b.getId(), l.getId()));
        post("labels", "{\"taskIds\":" + ids(a, b) + ",\"labelId\":" + l.getId() + "}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(1))
                .andExpect(jsonPath("$.results[1].success").value(false));
        assertEquals(2, taskLabelRepository.count());

        Task c = task(project, TaskStatus.TODO);
        post("labels", "{\"taskIds\":" + ids(c, b) + ",\"labelId\":" + l.getId() + ",\"mode\":\"TRANSACTIONAL\"}", alice)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false));
        assertEquals(2, taskLabelRepository.count());
    }

    @Test
    void bulkLabelWithUnknownOrForeignLabelIs404() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        post("labels", "{\"taskIds\":" + ids(a) + ",\"labelId\":999999}", alice).andExpect(status().isNotFound());
        Label foreign = label(other, "x");
        post("labels", "{\"taskIds\":" + ids(a) + ",\"labelId\":" + foreign.getId() + "}", alice)
                .andExpect(status().isNotFound());
    }

    @Test
    void missingProjectIs404() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/projects/99999/bulk/status").with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskIds\":[1],\"status\":\"TODO\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonMemberIs403AndAnonymousIs401() throws Exception {
        Task a = task(project, TaskStatus.TODO);
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        String body = "{\"taskIds\":" + ids(a) + ",\"status\":\"IN_PROGRESS\"}";
        post("status", body, alice).andExpect(status().isForbidden());
        post("status", body, user("owner").roles("MEMBER")).andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/projects/" + project.getId() + "/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }
}
