package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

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
public class PortfolioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private String adminToken;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("portfolio_admin", "portfolio_admin@corp.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest pReq = new ProjectRequest("Portfolio Test Project", "Desc", "portfolio_admin@corp.com");
        String pRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(pRes, "$.id")).longValue();

        TaskRequest tReq = new TaskRequest("Portfolio Task 1", "Desc", TaskStatus.DONE, TaskPriority.HIGH, LocalDate.now().plusDays(1), "worker@corp.com", null, null, 5.0);
        tReq.setResolutionComment("Resolved");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(tReq)))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "portfolio_admin", roles = {"ADMIN"})
    public void testGetPortfolioReportEndpoint() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalTasks", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalCompletedTasks", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.tasksByStatus", notNullValue()))
                .andExpect(jsonPath("$.projectSummaries", notNullValue()));
    }

    @Test
    @WithMockUser(username = "portfolio_admin", roles = {"ADMIN"})
    public void testGetPortfolioReportWithFiltering() throws Exception {
        mockMvc.perform(get("/api/portfolio")
                .param("ownerEmail", "portfolio_admin@corp.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects", is(1)))
                .andExpect(jsonPath("$.projectSummaries[0].projectId", is(projectId.intValue())));
    }

    @Test
    public void testUnauthenticatedCannotAccessPortfolioReport() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isUnauthorized());
    }
}
