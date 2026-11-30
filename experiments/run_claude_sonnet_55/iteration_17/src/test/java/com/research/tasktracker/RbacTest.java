package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RbacTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanUp() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private String registerAndGetToken(String username) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    private String loginToken(String username) throws Exception {
        String res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCannotCreateProject() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nope\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        assertEquals(0, projectRepository.count());
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCannotDeleteProject() throws Exception {
        Project p = saveProject("Keep");
        mockMvc.perform(delete("/api/projects/" + p.getId()))
                .andExpect(status().isForbidden());
        assertEquals(1, projectRepository.count());
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCanReadAndUpdateProjectsAndCreateTasks() throws Exception {
        Project p = saveProject("Shared");
        mockMvc.perform(get("/api/projects")).andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + p.getId())).andExpect(status().isOk());
        mockMvc.perform(put("/api/projects/" + p.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/projects/" + p.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void adminCanCreateAndDeleteProject() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Admin project\"}"))
                .andExpect(status().isCreated());
        Project p = saveProject("Doomed");
        mockMvc.perform(delete("/api/projects/" + p.getId()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void adminDeletingMissingProjectIs404() throws Exception {
        mockMvc.perform(delete("/api/projects/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void adminCreateWithBlankNameIs400() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedCreateIs401() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtRolesAreEnforced() throws Exception {
        String adminToken = registerAndGetToken("admin");
        String memberToken = registerAndGetToken("bob");

        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void registerAssignsDefaultMemberRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"carl\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MEMBER"));
        assertEquals(Role.MEMBER, userRepository.findByUsername("carl").orElseThrow().getRole());
    }

    @Test
    void adminCanPromoteMemberWhoThenCreatesProject() throws Exception {
        String adminToken = registerAndGetToken("admin");
        registerAndGetToken("dana");

        mockMvc.perform(put("/api/admin/users/dana/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        String newToken = loginToken("dana");
        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + newToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Promoted\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void memberCannotChangeRoles() throws Exception {
        String memberToken = registerAndGetToken("eve");
        mockMvc.perform(put("/api/admin/users/eve/role")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        assertEquals(Role.MEMBER, userRepository.findByUsername("eve").orElseThrow().getRole());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void updateRoleForMissingUserIs404() throws Exception {
        mockMvc.perform(put("/api/admin/users/nobody/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void updateRoleWithInvalidRoleIs400() throws Exception {
        registerAndGetToken("frank");
        mockMvc.perform(put("/api/admin/users/frank/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPERUSER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "a", roles = "ADMIN")
    void updateRoleWithMissingRoleIs400() throws Exception {
        registerAndGetToken("gina");
        mockMvc.perform(put("/api/admin/users/gina/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
