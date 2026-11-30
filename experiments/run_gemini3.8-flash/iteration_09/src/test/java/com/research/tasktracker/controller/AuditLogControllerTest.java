package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AuditLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    public void testUnauthorizedUserCannotAccessAuditLogs() throws Exception {
        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"MEMBER"})
    public void testMemberForbiddenFromAccessingAuditLogs() throws Exception {
        mockMvc.perform(get("/api/audit-logs"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testAdminCanRetrieveAuditLogs() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Logged Project", "Will be logged");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projectIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        Long projectId = projectIdNum.longValue();

        mockMvc.perform(get("/api/audit-logs")
                .param("entityName", "Project")
                .param("entityId", projectId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$[0].entityName", is("Project")))
                .andExpect(jsonPath("$[0].entityId", is(projectId.intValue())))
                .andExpect(jsonPath("$[0].action", is("CREATE")))
                .andExpect(jsonPath("$[0].principal", is("admin@example.com")))
                .andExpect(jsonPath("$[0].timestamp", notNullValue()));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testAdminCanGetAuditLogById() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Audit Single Test", "Desc");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projectIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        Long projectId = projectIdNum.longValue();

        String logsRes = mockMvc.perform(get("/api/audit-logs/entity/Project/" + projectId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Number logIdNum = com.jayway.jsonpath.JsonPath.read(logsRes, "$[0].id");
        Long logId = logIdNum.longValue();

        mockMvc.perform(get("/api/audit-logs/" + logId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(logId.intValue())))
                .andExpect(jsonPath("$.entityName", is("Project")))
                .andExpect(jsonPath("$.entityId", is(projectId.intValue())));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testGetAuditLogByIdNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/api/audit-logs/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testAuditLogPagination() throws Exception {
        ProjectRequest p1 = new ProjectRequest("Audit Page P1", "Desc 1");
        ProjectRequest p2 = new ProjectRequest("Audit Page P2", "Desc 2");
        mockMvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(p1)));
        mockMvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(p2)));

        mockMvc.perform(get("/api/audit-logs")
                .param("page", "0")
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", notNullValue()))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(2)));
    }

    @Test
    public void testUserRegistrationGeneratesAuditLog() throws Exception {
        RegisterRequest reg = new RegisterRequest("audituser", "audituser@example.com", "password123", "MEMBER");
        String regRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number userIdNum = com.jayway.jsonpath.JsonPath.read(regRes, "$.id");
        Long userId = userIdNum.longValue();

        RegisterRequest adminReg = new RegisterRequest("adminAuditChecker", "adminaudit@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        mockMvc.perform(get("/api/audit-logs/entity/User/" + userId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].entityName", is("User")))
                .andExpect(jsonPath("$[0].entityId", is(userId.intValue())))
                .andExpect(jsonPath("$[0].action", is("CREATE")))
                .andExpect(jsonPath("$[0].principal", is("audituser")));
    }
}
