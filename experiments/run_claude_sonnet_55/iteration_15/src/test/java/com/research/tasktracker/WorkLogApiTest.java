package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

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
class WorkLogApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private WorkLogRepository workLogRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Task task;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor mallory = user("mallory").roles("MEMBER");
    private final RequestPostProcessor boss = user("boss").roles("ADMIN");

    @BeforeEach
    void setUp() {
        workLogRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
        task = newTask("T", 10.0);
    }

    private Task newTask(String title, Double est) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle(title);
        t.setEstimatedHours(est);
        return taskRepository.save(t);
    }

    private String json(String hours, String date) {
        return "{\"hours\":" + hours + ",\"workDate\":" + (date == null ? "null" : "\"" + date + "\"")
                + ",\"description\":\"did stuff\"}";
    }

    private long log(Task t, String hours, RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/tasks/" + t.getId() + "/worklogs").with(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(hours, LocalDate.now().toString())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void createReturnsWorkLog() throws Exception {
        mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs").with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("2.5", LocalDate.now().toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author").value("alice"))
                .andExpect(jsonPath("$.hours").value(2.5))
                .andExpect(jsonPath("$.taskId").value(task.getId()))
                .andExpect(jsonPath("$.description").value("did stuff"));
    }

    @Test
    void invalidInputIs400() throws Exception {
        String today = LocalDate.now().toString();
        String[] bodies = {json("0", today), json("-1", today), json("25", today),
                json("1", null), json("1", LocalDate.now().plusDays(1).toString()),
                "{\"workDate\":\"" + today + "\"}"};
        for (String b : bodies) {
            mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs").with(alice)
                            .contentType(MediaType.APPLICATION_JSON).content(b))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(0, workLogRepository.count());
    }

    @Test
    void missingTaskIs404() throws Exception {
        mockMvc.perform(post("/api/tasks/99999/worklogs").with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("1", LocalDate.now().toString())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/worklogs").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/99999/time-summary").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/time-summary").with(alice)).andExpect(status().isNotFound());
    }

    @Test
    void listReturnsLogs() throws Exception {
        log(task, "1", alice);
        log(task, "2", alice);
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/worklogs").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void taskSummaryComparesLoggedToEstimate() throws Exception {
        log(task, "2.5", alice);
        log(task, "1.5", mallory);
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/time-summary").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours").value(10.0))
                .andExpect(jsonPath("$.loggedHours").value(4.0))
                .andExpect(jsonPath("$.remainingHours").value(6.0))
                .andExpect(jsonPath("$.overBudget").value(false));
    }

    @Test
    void overBudgetFlagged() throws Exception {
        Task small = newTask("Small", 1.0);
        log(small, "3", alice);
        mockMvc.perform(get("/api/tasks/" + small.getId() + "/time-summary").with(alice))
                .andExpect(jsonPath("$.overBudget").value(true))
                .andExpect(jsonPath("$.remainingHours").value(-2.0));
    }

    @Test
    void projectSummaryAggregatesAllTasks() throws Exception {
        Task other = newTask("Other", 5.0);
        newTask("NoEstimate", null);
        log(task, "2", alice);
        log(other, "1", alice);
        mockMvc.perform(get("/api/projects/" + project.getId() + "/time-summary").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours").value(15.0))
                .andExpect(jsonPath("$.loggedHours").value(3.0))
                .andExpect(jsonPath("$.remainingHours").value(12.0))
                .andExpect(jsonPath("$.overBudget").value(false));
    }

    @Test
    void setEstimate() throws Exception {
        Task t = newTask("E", null);
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/estimate").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estimatedHours\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedHours").value(8.0));
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/estimate").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estimatedHours\":0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/tasks/99999/estimate").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estimatedHours\":3}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void authorUpdatesOthersForbiddenAdminAllowed() throws Exception {
        long id = log(task, "1", alice);
        mockMvc.perform(put("/api/worklogs/" + id).with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("3", LocalDate.now().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(3.0));
        mockMvc.perform(put("/api/worklogs/" + id).with(mallory)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("4", LocalDate.now().toString())))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/worklogs/" + id).with(mallory))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/worklogs/" + id).with(boss))
                .andExpect(status().isNoContent());
        assertEquals(0, workLogRepository.count());
    }

    @Test
    void updateOrDeleteMissingIs404() throws Exception {
        mockMvc.perform(put("/api/worklogs/99999").with(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("1", LocalDate.now().toString())))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/worklogs/99999").with(alice)).andExpect(status().isNotFound());
    }

    @Test
    void deletingTaskRemovesWorkLogs() throws Exception {
        log(task, "1", alice);
        mockMvc.perform(delete("/api/tasks/" + task.getId()).with(alice))
                .andExpect(status().isNoContent());
        assertEquals(0, workLogRepository.count());
    }

    @Test
    void unauthenticatedIs401() throws Exception {
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/worklogs"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/projects/" + project.getId() + "/time-summary"))
                .andExpect(status().isUnauthorized());
    }
}
