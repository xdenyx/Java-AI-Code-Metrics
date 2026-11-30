package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.ShiftDeadlineRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateTaskPriorityRequest;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TaskPriorityAndOverdueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String memberToken;
    private Long projectId;
    private Long secondProjectId;

    @BeforeEach
    void setUp() throws Exception {
        auditLogRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Admin", "priority-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("priority-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Member", "priority-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        projectId = createProject(adminToken, "Priority Alpha");
        secondProjectId = createProject(adminToken, "Priority Beta");
    }

    private Long createProject(String adminToken, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, "Desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTask(Long targetProjectId, TaskRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + targetProjectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void createTask_shouldHandleAllPriorityLevelsAndOverdueFlagging() throws Exception {
        LocalDate today = LocalDate.now();

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Default Medium", "No priority specified", TaskStatus.TODO, today.plusDays(2), null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority", is("MEDIUM")))
                .andExpect(jsonPath("$.overdue", is(false)));

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Urgent Overdue", "Missed deadline", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, today.minusDays(3), null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.overdue", is(true)));

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Done Past Due", "Already finished", TaskStatus.DONE, TaskPriority.HIGH, today.minusDays(5), null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority", is("HIGH")))
                .andExpect(jsonPath("$.overdue", is(false)));

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Invalid\",\"priority\":\"CRITICAL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void overdueEndpointsAndSearchFilters_shouldReturnExpectedTasks() throws Exception {
        LocalDate today = LocalDate.now();
        createTask(projectId, new TaskRequest("Alpha Overdue Urgent", null, TaskStatus.TODO, TaskPriority.URGENT, today.minusDays(5), null));
        createTask(projectId, new TaskRequest("Alpha Overdue Low", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW, today.minusDays(1), null));
        createTask(projectId, new TaskRequest("Alpha Done", null, TaskStatus.DONE, TaskPriority.URGENT, today.minusDays(2), null));
        createTask(projectId, new TaskRequest("Alpha Due Today", null, TaskStatus.TODO, TaskPriority.HIGH, today, null));
        createTask(secondProjectId, new TaskRequest("Beta Overdue High", null, TaskStatus.TODO, TaskPriority.HIGH, today.minusDays(3), null));

        mockMvc.perform(get("/api/tasks/overdue")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].title", is("Alpha Overdue Urgent")))
                .andExpect(jsonPath("$[1].title", is("Beta Overdue High")))
                .andExpect(jsonPath("$[2].title", is("Alpha Overdue Low")));

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/overdue")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Alpha Overdue Urgent", "Alpha Overdue Low")));

        mockMvc.perform(get("/api/tasks")
                        .param("priority", "URGENT")
                        .param("overdue", "true")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Alpha Overdue Urgent")));

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/search")
                        .param("overdue", "false")
                        .param("sort", "priority,asc")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Alpha Done", "Alpha Due Today")));

        mockMvc.perform(get("/api/projects/99999/tasks/overdue")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks")
                        .param("priority", "INVALID")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void updatePriorityAndShiftDeadline_shouldEnforceRulesAndReturnAppropriateStatuses() throws Exception {
        LocalDate today = LocalDate.now();
        Long overdueTaskId = createTask(projectId, new TaskRequest(
                "Reschedule Me", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, today.minusDays(2), null));
        Long futureTaskId = createTask(projectId, new TaskRequest(
                "Future Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, today.plusDays(10), null));
        Long doneTaskId = createTask(projectId, new TaskRequest(
                "Completed Task", "Desc", TaskStatus.DONE, TaskPriority.HIGH, today.plusDays(5), null));

        mockMvc.perform(patch("/api/tasks/" + overdueTaskId + "/priority")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskPriorityRequest(TaskPriority.URGENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.overdue", is(true)));

        mockMvc.perform(patch("/api/tasks/" + overdueTaskId + "/deadline")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ShiftDeadlineRequest(today.plusDays(4)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate", is(today.plusDays(4).toString())))
                .andExpect(jsonPath("$.overdue", is(false)));

        mockMvc.perform(patch("/api/tasks/" + futureTaskId + "/deadline")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ShiftDeadlineRequest(today.minusDays(1)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/" + futureTaskId + "/deadline")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ShiftDeadlineRequest(today.plusDays(5)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/" + doneTaskId + "/deadline")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ShiftDeadlineRequest(today.plusDays(15)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(put("/api/tasks/" + futureTaskId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Future Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, today.plusDays(3), null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(put("/api/tasks/" + futureTaskId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskRequest(
                                "Future Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/tasks/99999/priority")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTaskPriorityRequest(TaskPriority.HIGH))))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/tasks/" + futureTaskId + "/priority")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedRequestsToNewEndpoints_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/tasks/overdue"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/tasks/1/priority")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priority\":\"HIGH\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/tasks/1/deadline")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dueDate\":\"2027-01-01\"}"))
                .andExpect(status().isUnauthorized());
    }
}
