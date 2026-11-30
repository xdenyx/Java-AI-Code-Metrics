package com.research.tasktracker;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WorkflowApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskStatusTransitionRepository transitionRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        transitionRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
    }

    private Task task(TaskStatus status) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle("T");
        t.setStatus(status);
        return taskRepository.save(t);
    }

    private ResultActions move(Task t, String status, String comment, RequestPostProcessor who) throws Exception {
        String body = "{\"status\":" + (status == null ? "null" : "\"" + status + "\"")
                + (comment == null ? "" : ",\"comment\":\"" + comment + "\"") + "}";
        return mockMvc.perform(post("/api/tasks/" + t.getId() + "/transition").with(who)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void memberCanWalkThroughReviewToDone() throws Exception {
        Task t = task(TaskStatus.TODO);
        move(t, "IN_PROGRESS", null, alice).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        move(t, "IN_REVIEW", null, alice).andExpect(status().isOk());
        move(t, "DONE", "All acceptance criteria met", alice).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/transitions").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].fromStatus").value("TODO"))
                .andExpect(jsonPath("$[2].toStatus").value("DONE"))
                .andExpect(jsonPath("$[2].comment").value("All acceptance criteria met"))
                .andExpect(jsonPath("$[2].actor").value("alice"));
        assertEquals(3, transitionRepository.count());
    }

    @Test
    void blockedRequiresComment() throws Exception {
        Task t = task(TaskStatus.IN_PROGRESS);
        move(t, "BLOCKED", null, alice).andExpect(status().isBadRequest());
        move(t, "BLOCKED", "   ", alice).andExpect(status().isBadRequest());
        move(t, "BLOCKED", "Waiting for API keys", alice).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
        move(t, "IN_PROGRESS", null, alice).andExpect(status().isOk());
    }

    @Test
    void doneRequiresComment() throws Exception {
        Task t = task(TaskStatus.IN_REVIEW);
        move(t, "DONE", null, alice).andExpect(status().isBadRequest());
        assertEquals(TaskStatus.IN_REVIEW, taskRepository.findById(t.getId()).orElseThrow().getStatus());
    }

    @Test
    void disallowedTransitionIs400() throws Exception {
        Task t = task(TaskStatus.TODO);
        move(t, "DONE", "skip", boss).andExpect(status().isBadRequest());
        move(t, "ARCHIVED", null, boss).andExpect(status().isBadRequest());
        move(t, "TODO", null, alice).andExpect(status().isBadRequest());
        Task b = task(TaskStatus.BACKLOG);
        move(b, "IN_PROGRESS", null, alice).andExpect(status().isBadRequest());
    }

    @Test
    void memberCannotForceDoneOrArchive() throws Exception {
        Task t = task(TaskStatus.IN_PROGRESS);
        move(t, "DONE", "force", alice).andExpect(status().isForbidden());
        move(t, "DONE", "force", boss).andExpect(status().isOk());
        move(t, "ARCHIVED", null, alice).andExpect(status().isForbidden());
        move(t, "ARCHIVED", null, boss).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        move(t, "BACKLOG", null, alice).andExpect(status().isForbidden());
        move(t, "BACKLOG", null, boss).andExpect(status().isOk());
    }

    @Test
    void invalidPayloadIs400() throws Exception {
        Task t = task(TaskStatus.TODO);
        move(t, null, null, alice).andExpect(status().isBadRequest());
        move(t, "FLYING", null, alice).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/transition").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingTaskIs404() throws Exception {
        mockMvc.perform(post("/api/tasks/99999/transition").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/allowed-transitions").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/transitions").with(alice)).andExpect(status().isNotFound());
    }

    @Test
    void allowedTransitionsDependOnRole() throws Exception {
        Task t = task(TaskStatus.IN_PROGRESS);
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/allowed-transitions").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0]").value("IN_REVIEW"));
        mockMvc.perform(get("/api/tasks/" + t.getId() + "/allowed-transitions").with(boss))
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void genericUpdateCannotEnterWorkflowStatuses() throws Exception {
        Task t = task(TaskStatus.IN_PROGRESS);
        mockMvc.perform(put("/api/tasks/" + t.getId()).with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"status\":\"BLOCKED\"}"))
                .andExpect(status().isBadRequest());
        Task blocked = task(TaskStatus.BLOCKED);
        mockMvc.perform(put("/api/tasks/" + blocked.getId()).with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"status\":\"TODO\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/tasks/" + blocked.getId()).with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Renamed\",\"status\":\"BLOCKED\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void nonMemberIsForbiddenAndAnonymousIs401() throws Exception {
        Task t = task(TaskStatus.TODO);
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        move(t, "IN_PROGRESS", null, alice).andExpect(status().isForbidden());
        move(t, "IN_PROGRESS", null, user("owner").roles("MEMBER")).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t.getId() + "/transition")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletingTaskRemovesHistory() throws Exception {
        Task t = task(TaskStatus.TODO);
        move(t, "IN_PROGRESS", null, alice).andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/tasks/" + t.getId()).with(alice))
                .andExpect(status().isNoContent());
        assertEquals(0, transitionRepository.count());
    }
}
