package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.RateLimiterService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TaskSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String memberToken;
    private Long alphaProjectId;
    private Long betaProjectId;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiterService.clear();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Search Admin", "search-admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("search-admin@team.com", "admin123"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        MvcResult memberRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Search Member", "search-member@team.com", "member123"))))
                .andExpect(status().isCreated())
                .andReturn();
        memberToken = objectMapper.readTree(memberRegister.getResponse().getContentAsString()).get("token").asText();

        alphaProjectId = createProject(adminToken, "Project Alpha", "Core platform");
        betaProjectId = createProject(adminToken, "Project Beta", "Analytics service");

        createTask(alphaProjectId, new TaskRequest(
                "Implement OAuth2 login",
                "Add JWT and OAuth2 flow",
                TaskStatus.IN_PROGRESS,
                LocalDate.of(2025, 10, 10),
                "alice@team.com"
        ));
        createTask(alphaProjectId, new TaskRequest(
                "Write search documentation",
                null,
                TaskStatus.TODO,
                LocalDate.of(2025, 10, 20),
                "bob@team.com"
        ));
        createTask(alphaProjectId, new TaskRequest(
                "Fix database index",
                "Optimize query performance for OAuth tokens",
                TaskStatus.DONE,
                LocalDate.of(2025, 11, 5),
                "alice@team.com"
        ));
        createTask(betaProjectId, new TaskRequest(
                "Build reporting dashboard",
                "Charts for weekly metrics",
                TaskStatus.TODO,
                LocalDate.of(2025, 10, 15),
                "carol@team.com"
        ));
        createTask(betaProjectId, new TaskRequest(
                "Deploy analytics worker",
                "Background job without due date",
                TaskStatus.IN_PROGRESS,
                null,
                "bob@team.com"
        ));
    }

    private Long createProject(String adminToken, String name, String description) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest(name, description))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void createTask(Long projectId, TaskRequest request) throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    void searchTasks_byStatus_shouldReturnMatchingTasks() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("status", "IN_PROGRESS")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Implement OAuth2 login", "Deploy analytics worker")));
    }

    @Test
    void searchTasks_byDueDateRange_shouldReturnInclusiveMatches() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("dueDateFrom", "2025-10-10")
                        .param("dueDateTo", "2025-10-20")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder(
                        "Implement OAuth2 login",
                        "Write search documentation",
                        "Build reporting dashboard"
                )));
    }

    @Test
    void searchTasks_byKeyword_shouldMatchTitleAndDescriptionCaseInsensitively() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("keyword", "oauth")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Implement OAuth2 login", "Fix database index")));

        mockMvc.perform(get("/api/tasks")
                        .param("keyword", "SEARCH")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Write search documentation")));
    }

    @Test
    void searchTasks_withCombinedFilters_shouldReturnIntersection() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("projectId", alphaProjectId.toString())
                        .param("status", "DONE")
                        .param("dueDateFrom", "2025-11-01")
                        .param("keyword", "tokens")
                        .param("assigneeEmail", "ALICE@TEAM.COM")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Fix database index")));
    }

    @Test
    void searchTasks_withPaginationAndSorting_shouldReturnExpectedPages() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "title,asc")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page", is(0)))
                .andExpect(jsonPath("$.size", is(2)))
                .andExpect(jsonPath("$.totalElements", is(5)))
                .andExpect(jsonPath("$.totalPages", is(3)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(false)))
                .andExpect(jsonPath("$.content[0].title", is("Build reporting dashboard")))
                .andExpect(jsonPath("$.content[1].title", is("Deploy analytics worker")));

        mockMvc.perform(get("/api/tasks")
                        .param("page", "2")
                        .param("size", "2")
                        .param("sort", "title,asc")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page", is(2)))
                .andExpect(jsonPath("$.first", is(false)))
                .andExpect(jsonPath("$.last", is(true)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Write search documentation")));
    }

    @Test
    void searchTasksByProject_shouldScopeToProject() throws Exception {
        mockMvc.perform(get("/api/projects/" + betaProjectId + "/tasks/search")
                        .param("status", "TODO")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Build reporting dashboard")));
    }

    @Test
    void searchTasks_whenProjectNotFound_shouldReturn404() throws Exception {
        mockMvc.perform(get("/api/projects/99999/tasks/search")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(get("/api/tasks")
                        .param("projectId", "99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void searchTasks_withInvalidParameters_shouldReturn400() throws Exception {
        mockMvc.perform(get("/api/tasks")
                        .param("dueDateFrom", "2025-11-10")
                        .param("dueDateTo", "2025-10-01")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks")
                        .param("status", "UNKNOWN_STATUS")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks")
                        .param("dueDateFrom", "not-a-date")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks")
                        .param("sort", "nonExistentField,asc")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(get("/api/tasks")
                        .param("size", "101")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void searchTasks_withoutAuthentication_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        mockMvc.perform(get("/api/projects/" + alphaProjectId + "/tasks/search"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }
}
