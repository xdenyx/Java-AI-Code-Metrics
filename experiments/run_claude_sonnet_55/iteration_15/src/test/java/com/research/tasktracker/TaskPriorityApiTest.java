package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.AuditLogRepository;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "tester", roles = "ADMIN")
class TaskPriorityApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private long projectId;

    @BeforeEach
    void setUp() throws Exception {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        projectId = projectRepository.save(p).getId();
    }

    private long createTask(String json) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void defaultPriorityIsMedium() throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void createWithPriority() throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("URGENT"));
    }

    @Test
    void invalidPriorityIs400() throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"priority\":\"CRITICAL\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateChangesPriority() throws Exception {
        long id = createTask("{\"title\":\"A\",\"priority\":\"LOW\"}");
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void overdueTaskIsFlaggedAndListed() throws Exception {
        String past = LocalDate.now().minusDays(2).toString();
        String future = LocalDate.now().plusDays(2).toString();
        long overdueId = createTask("{\"title\":\"Late\",\"dueDate\":\"" + past + "\"}");
        createTask("{\"title\":\"Fine\",\"dueDate\":\"" + future + "\"}");
        createTask("{\"title\":\"Done\",\"status\":\"DONE\",\"dueDate\":\"" + past + "\"}");
        createTask("{\"title\":\"NoDate\"}");

        mockMvc.perform(get("/api/tasks/" + overdueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdue").value(true));
        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Late"));
    }

    @Test
    void overdueForMissingProjectIs404() throws Exception {
        mockMvc.perform(get("/api/projects/99999/tasks/overdue"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shiftingDueDateIntoPastIs400() throws Exception {
        String future = LocalDate.now().plusDays(5).toString();
        long id = createTask("{\"title\":\"A\",\"dueDate\":\"" + future + "\"}");
        String past = LocalDate.now().minusDays(1).toString();
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"dueDate\":\"" + past + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shiftingDueDateForwardIsOk() throws Exception {
        String future = LocalDate.now().plusDays(5).toString();
        long id = createTask("{\"title\":\"A\",\"dueDate\":\"" + future + "\"}");
        String later = LocalDate.now().plusDays(20).toString();
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"dueDate\":\"" + later + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(later));
    }

    @Test
    void shiftingDueDateOfDoneTaskIs400() throws Exception {
        String future = LocalDate.now().plusDays(5).toString();
        long id = createTask("{\"title\":\"A\",\"status\":\"DONE\",\"dueDate\":\"" + future + "\"}");
        String later = LocalDate.now().plusDays(20).toString();
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"A\",\"dueDate\":\"" + later + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithAnonymousUser
    void anonymousOverdueIs401() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/overdue"))
                .andExpect(status().isUnauthorized());
    }
}
