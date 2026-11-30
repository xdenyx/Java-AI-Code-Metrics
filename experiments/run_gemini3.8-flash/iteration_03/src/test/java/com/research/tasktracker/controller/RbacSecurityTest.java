package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class RbacSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberCannotCreateProjectReturns403() throws Exception {
        ProjectRequest request = new ProjectRequest("Member Project", "Should fail");

        mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberCannotDeleteProjectReturns403() throws Exception {
        mockMvc.perform(delete("/api/projects/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @WithMockUser(username = "adminuser@example.com", roles = {"ADMIN"})
    public void testAdminCanCreateAndDeleteProject() throws Exception {
        ProjectRequest request = new ProjectRequest("Admin Project", "Admin can create");
        String createResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Admin Project")))
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(createResponse, "$.id");
        Long projectId = idNumber.longValue();

        mockMvc.perform(delete("/api/projects/" + projectId))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberCanAccessAndModifyAllowedProjectResources() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk());
    }

    @Test
    public void testEndToEndRbacFlowWithTokens() throws Exception {
        RegisterRequest adminRegister = new RegisterRequest("realAdmin", "admin@corp.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminRegister)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("ADMIN")))
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        RegisterRequest memberRegister = new RegisterRequest("realMember", "member@corp.com", "password123", "MEMBER");
        String memberRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberRegister)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("MEMBER")))
                .andReturn().getResponse().getContentAsString();
        String memberToken = com.jayway.jsonpath.JsonPath.read(memberRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("RBAC Test Project", "For testing token-based RBAC");

        mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        String createdProjectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number projectIdNumber = com.jayway.jsonpath.JsonPath.read(createdProjectRes, "$.id");
        Long projectId = projectIdNumber.longValue();

        mockMvc.perform(get("/api/projects/" + projectId)
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("RBAC Test Project")));

        ProjectRequest updateRequest = new ProjectRequest("RBAC Test Project Updated", "Updated by member");
        mockMvc.perform(put("/api/projects/" + projectId)
                .header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("RBAC Test Project Updated")));

        TaskRequest taskRequest = new TaskRequest("Member Task", "Created by member", TaskStatus.TODO, null, "member@corp.com");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/projects/" + projectId)
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));

        mockMvc.perform(delete("/api/projects/" + projectId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    public void testRegisterInvalidRoleFailsWithBadRequest() throws Exception {
        RegisterRequest invalidRoleRequest = new RegisterRequest("badRoleUser", "badrole@example.com", "password123", "SUPER_ADMIN");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRoleRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Invalid role. Role must be either ADMIN or MEMBER")));
    }
}
