package com.research.tasktracker;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDateTime;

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
class SlaApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private SlaPolicyRepository slaPolicyRepository;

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
        slaPolicyRepository.deleteAll();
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

    private String policies() {
        return "/api/projects/" + project.getId() + "/sla-policies";
    }

    private String body(int start, int resolve) {
        return "{\"startWithinMinutes\":" + start + ",\"resolveWithinMinutes\":" + resolve + "}";
    }

    private Task task(TaskPriority priority, TaskStatus status, long ageMinutes) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle("T");
        t.setPriority(priority);
        t.setStatus(status);
        t.setCreatedAt(LocalDateTime.now().minusMinutes(ageMinutes));
        return taskRepository.save(t);
    }

    @Test
    void ownerCanDefineListAndDeletePolicy() throws Exception {
        mockMvc.perform(put(policies() + "/URGENT").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(120, 1440)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.startWithinMinutes").value(120))
                .andExpect(jsonPath("$.resolveWithinMinutes").value(1440));
        mockMvc.perform(put(policies() + "/URGENT").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body(60, 600)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startWithinMinutes").value(60));
        mockMvc.perform(get(policies()).with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(delete(policies() + "/URGENT").with(owner)).andExpect(status().isNoContent());
        mockMvc.perform(delete(policies() + "/URGENT").with(owner)).andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsAre400() throws Exception {
        mockMvc.perform(put(policies() + "/HIGH").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(0, 10)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(policies() + "/HIGH").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(100, 10)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(policies() + "/HIGH").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(policies() + "/CRITICAL").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(1, 2)))
                .andExpect(status().isBadRequest());
        assertEquals(0, slaPolicyRepository.count());
    }

    @Test
    void nonOwnersAreForbidden() throws Exception {
        mockMvc.perform(put(policies() + "/HIGH").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body(1, 2)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla/check").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(policies()).with(outsider)).andExpect(status().isForbidden());
    }

    @Test
    void missingProjectIs404() throws Exception {
        mockMvc.perform(put("/api/projects/99999/sla-policies/HIGH").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body(1, 2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/99999/sla/check").with(boss)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/sla-policies").with(boss)).andExpect(status().isNotFound());
    }

    @Test
    void anonymousIs401() throws Exception {
        mockMvc.perform(get(policies())).andExpect(status().isUnauthorized());
    }

    @Test
    void checkEscalatesAndReassignsToOwner() throws Exception {
        mockMvc.perform(put(policies() + "/HIGH").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(60, 600)))
                .andExpect(status().isOk());
        Task late = task(TaskPriority.HIGH, TaskStatus.TODO, 180);
        Task fresh = task(TaskPriority.HIGH, TaskStatus.TODO, 10);
        Task done = task(TaskPriority.HIGH, TaskStatus.DONE, 5000);
        Task other = task(TaskPriority.LOW, TaskStatus.TODO, 5000);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla/check").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalated").value(1))
                .andExpect(jsonPath("$.escalatedTaskIds[0]").value(late.getId()));

        Task reloaded = taskRepository.findById(late.getId()).orElseThrow();
        assertEquals(TaskPriority.URGENT, reloaded.getPriority());
        assertEquals("olivia", reloaded.getAssigneeEmail());
        assertEquals(TaskPriority.HIGH, taskRepository.findById(fresh.getId()).orElseThrow().getPriority());
        assertEquals(TaskPriority.HIGH, taskRepository.findById(done.getId()).orElseThrow().getPriority());
        assertEquals(TaskPriority.LOW, taskRepository.findById(other.getId()).orElseThrow().getPriority());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla/check").with(boss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalated").value(0));
    }

    @Test
    void deletingProjectRemovesPolicies() throws Exception {
        mockMvc.perform(put(policies() + "/LOW").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(1, 2)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/projects/" + project.getId()).with(boss))
                .andExpect(status().isNoContent());
        assertEquals(0, slaPolicyRepository.count());
    }
}
