package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "sprint-tester@example.com", roles = "MEMBER")
class SprintControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title, TaskStatus status) {
        Task task = new Task(project, title);
        task.setStatus(status);
        return taskRepository.save(task);
    }

    private Long createSprint(Long projectId, String name) throws Exception {
        SprintRequest request = new SprintRequest(name, "goal",
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 15));
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }

    @Test
    void createSprintReturnsCreated() throws Exception {
        Project project = createProject("Alpha");
        SprintRequest request = new SprintRequest("Sprint 1", "Goal",
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 15));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Sprint 1"))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createSprintWithBlankNameReturnsBadRequest() throws Exception {
        Project project = createProject("Beta");
        SprintRequest request = new SprintRequest("", null, null, null);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createSprintForUnknownProjectReturnsNotFound() throws Exception {
        SprintRequest request = new SprintRequest("Sprint", null, null, null);

        mockMvc.perform(post("/api/projects/999999/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createSprintWithInvalidDateRangeReturnsBadRequest() throws Exception {
        Project project = createProject("Gamma");
        SprintRequest request = new SprintRequest("Sprint", null,
                LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sprints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listSprintsForProjectReturnsList() throws Exception {
        Project project = createProject("Delta");
        createSprint(project.getId(), "S1");
        createSprint(project.getId(), "S2");

        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getSprintByIdReturnsSprint() throws Exception {
        Project project = createProject("Epsilon");
        Long sprintId = createSprint(project.getId(), "Sprint X");

        mockMvc.perform(get("/api/sprints/" + sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sprintId))
                .andExpect(jsonPath("$.name").value("Sprint X"));
    }

    @Test
    void getUnknownSprintReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/sprints/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateSprintChangesName() throws Exception {
        Project project = createProject("Zeta");
        Long sprintId = createSprint(project.getId(), "Old");
        SprintRequest request = new SprintRequest("New", "new goal",
                LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 15));

        mockMvc.perform(put("/api/sprints/" + sprintId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"))
                .andExpect(jsonPath("$.goal").value("new goal"));
    }

    @Test
    void deleteSprintRemovesIt() throws Exception {
        Project project = createProject("Eta");
        Long sprintId = createSprint(project.getId(), "D");

        mockMvc.perform(delete("/api/sprints/" + sprintId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sprints/" + sprintId))
                .andExpect(status().isNotFound());
    }

    @Test
    void activateSprintTransitionsToActive() throws Exception {
        Project project = createProject("Theta");
        Long sprintId = createSprint(project.getId(), "A");

        mockMvc.perform(post("/api/sprints/" + sprintId + "/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void activateSecondSprintWhenAnotherIsActiveReturnsBadRequest() throws Exception {
        Project project = createProject("Iota");
        Long s1 = createSprint(project.getId(), "S1");
        Long s2 = createSprint(project.getId(), "S2");
        mockMvc.perform(post("/api/sprints/" + s1 + "/activate"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/sprints/" + s2 + "/activate"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void completeSprintMovesUnfinishedTasksToBacklog() throws Exception {
        Project project = createProject("Kappa");
        Task doneTask = createTask(project, "Done", TaskStatus.DONE);
        Task todoTask = createTask(project, "Todo", TaskStatus.TODO);

        Long sprintId = createSprint(project.getId(), "S");
        mockMvc.perform(post("/api/sprints/" + sprintId + "/activate"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + doneTask.getId()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + todoTask.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/sprints/" + sprintId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Done task remains in the sprint
        mockMvc.perform(get("/api/tasks/" + doneTask.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprintId));

        // Unfinished task is moved back to backlog
        mockMvc.perform(get("/api/tasks/" + todoTask.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(nullValue()));
    }

    @Test
    void completePlannedSprintReturnsBadRequest() throws Exception {
        Project project = createProject("Lambda");
        Long sprintId = createSprint(project.getId(), "S");

        mockMvc.perform(post("/api/sprints/" + sprintId + "/complete"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assignTaskToSprintSucceeds() throws Exception {
        Project project = createProject("Mu");
        Task task = createTask(project, "T", TaskStatus.TODO);
        Long sprintId = createSprint(project.getId(), "S");

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskIds[0]").value(task.getId()));

        mockMvc.perform(get("/api/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprintId));
    }

    @Test
    void assignTaskFromOtherProjectReturnsBadRequest() throws Exception {
        Project projectA = createProject("NuA");
        Project projectB = createProject("NuB");
        Task task = createTask(projectB, "Task", TaskStatus.TODO);
        Long sprintId = createSprint(projectA.getId(), "S");

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + task.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assignUnknownTaskReturnsNotFound() throws Exception {
        Project project = createProject("Xi");
        Long sprintId = createSprint(project.getId(), "S");

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void removeTaskFromSprintReturnsNoContent() throws Exception {
        Project project = createProject("Omicron");
        Task task = createTask(project, "T", TaskStatus.TODO);
        Long sprintId = createSprint(project.getId(), "S");
        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + task.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/sprints/" + sprintId + "/tasks/" + task.getId()))
                .andExpect(status().isNoContent());

        assertNull(taskRepository.findById(task.getId()).get().getSprint());
    }

    @Test
    void nonMemberCannotAccessProjectSprints() throws Exception {
        Project project = createProject("Pi");
        ProjectMembership other = new ProjectMembership();
        other.setProject(project);
        other.setUserEmail("other@example.com");
        other.setRole(ProjectRole.OWNER);
        membershipRepository.save(other);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/sprints"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListSprints() throws Exception {
        mockMvc.perform(get("/api/projects/1/sprints"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletingSprintReleasesTasks() throws Exception {
        Project project = createProject("Rho");
        Task task = createTask(project, "T", TaskStatus.TODO);
        Long sprintId = createSprint(project.getId(), "S");
        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + task.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/sprints/" + sprintId))
                .andExpect(status().isNoContent());

        assertEquals(0, sprintRepository.findAll().size());
        assertNull(taskRepository.findById(task.getId()).get().getSprint());
    }
}
