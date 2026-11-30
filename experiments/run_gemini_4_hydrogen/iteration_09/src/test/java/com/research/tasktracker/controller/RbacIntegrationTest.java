package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.UpdateUserRoleRequest;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String memberToken;
    private Long memberId;

    @BeforeEach
    void setUp() throws Exception {
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User("Alice Admin", "admin@team.com", passwordEncoder.encode("admin123"), Role.ADMIN);
        userRepository.save(admin);

        LoginRequest adminLogin = new LoginRequest("admin@team.com", "admin123");
        MvcResult adminLoginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("ADMIN")))
                .andReturn();
        adminToken = objectMapper.readTree(adminLoginResult.getResponse().getContentAsString()).get("token").asText();

        RegisterRequest memberRegister = new RegisterRequest("Bob Member", "member@team.com", "member123");
        MvcResult memberRegisterResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(memberRegister)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("MEMBER")))
                .andReturn();
        memberToken = objectMapper.readTree(memberRegisterResult.getResponse().getContentAsString()).get("token").asText();
        memberId = userRepository.findByEmailIgnoreCase("member@team.com").orElseThrow().getId();
    }

    @Test
    void adminCanCreateAndDeleteProject() throws Exception {
        ProjectRequest request = new ProjectRequest("Admin Project", "Created by admin");

        MvcResult createResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Admin Project")))
                .andReturn();

        Long projectId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void memberCannotCreateProject_shouldReturn403() throws Exception {
        ProjectRequest request = new ProjectRequest("Unauthorized Project", "Member should not create");

        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    void memberCannotDeleteProject_shouldReturn403() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Protected", "Desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(delete("/api/projects/99999")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void memberCanReadUpdateProjectsAndManageTasks() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Team Project", "Desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long projectId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/projects")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(put("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Team Project v2", "Updated"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Team Project v2")));

        TaskRequest taskRequest = new TaskRequest("Member Task", "Work item", TaskStatus.TODO, null, "member@team.com");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Member Task")));
    }

    @Test
    void memberCannotAccessUserManagementEndpoints_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(get("/api/users/" + memberId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        UpdateUserRoleRequest promoteSelf = new UpdateUserRoleRequest(Role.ADMIN);
        mockMvc.perform(patch("/api/users/" + memberId + "/role")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(promoteSelf)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void adminCanPromoteMemberToAdmin_andPromotedUserCanCreateProject() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        UpdateUserRoleRequest promoteRequest = new UpdateUserRoleRequest(Role.ADMIN);
        mockMvc.perform(patch("/api/users/" + memberId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(promoteRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("ADMIN")));

        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Promoted Project", "Now allowed"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Promoted Project")));
    }

    @Test
    void adminUserRoleEndpoints_validationAndNotFound_shouldReturn400And404() throws Exception {
        mockMvc.perform(patch("/api/users/99999/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRoleRequest(Role.ADMIN))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        mockMvc.perform(patch("/api/users/" + memberId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        mockMvc.perform(patch("/api/users/" + memberId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INVALID_ROLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void unauthenticatedRequestsToUserAndProjectEndpoints_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/projects/1"))
                .andExpect(status().isUnauthorized());
    }
}
