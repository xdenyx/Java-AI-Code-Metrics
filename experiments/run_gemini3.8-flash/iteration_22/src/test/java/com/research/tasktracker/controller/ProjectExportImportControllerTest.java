package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LabelRequest;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ProjectExportImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("exp_admin", "exp_admin@corp.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        RegisterRequest memberReg = new RegisterRequest("exp_member", "exp_member@corp.com", "password123", "MEMBER");
        String memberRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberReg)))
                .andReturn().getResponse().getContentAsString();
        this.memberToken = com.jayway.jsonpath.JsonPath.read(memberRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Export Web Project", "Desc for export", "exp_admin@corp.com");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(projectRes, "$.id")).longValue();

        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Feature", "#00FF00"))))
                .andExpect(status().isCreated());

        TaskRequest taskReq = new TaskRequest("Export Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(2), "dev@corp.com");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "exp_admin", roles = {"ADMIN"})
    public void testExportProjectEndpointSuccess() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/export"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.name", is("Export Web Project")))
                .andExpect(jsonPath("$.labels", hasSize(1)))
                .andExpect(jsonPath("$.labels[0].name", is("Feature")))
                .andExpect(jsonPath("$.tasks", hasSize(1)))
                .andExpect(jsonPath("$.tasks[0].title", is("Export Task 1")));
    }

    @Test
    @WithMockUser(username = "exp_admin", roles = {"ADMIN"})
    public void testExportNonExistentProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/export"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "exp_admin", roles = {"ADMIN"})
    public void testImportIntoExistingProjectWithOverwriteEndpoint() throws Exception {
        String exportJson = mockMvc.perform(get("/api/projects/" + projectId + "/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(post("/api/projects/" + projectId + "/import")
                .param("strategy", "OVERWRITE")
                .contentType(MediaType.APPLICATION_JSON)
                .content(exportJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.strategy", is("OVERWRITE")))
                .andExpect(jsonPath("$.tasksOverwritten", is(1)))
                .andExpect(jsonPath("$.tasksSkipped", is(0)));
    }

    @Test
    @WithMockUser(username = "exp_admin", roles = {"ADMIN"})
    public void testImportNewProjectEndpointSuccess() throws Exception {
        String exportJson = mockMvc.perform(get("/api/projects/" + projectId + "/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(post("/api/projects/import")
                .param("strategy", "SKIP")
                .contentType(MediaType.APPLICATION_JSON)
                .content(exportJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId", notNullValue()))
                .andExpect(jsonPath("$.tasksCreated", is(1)));
    }

    @Test
    @WithMockUser(username = "exp_member", roles = {"MEMBER"})
    public void testImportIntoProjectForbiddenIfNotOwnerReturns403() throws Exception {
        String exportJson = mockMvc.perform(get("/api/projects/" + projectId + "/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(post("/api/projects/" + projectId + "/import")
                .contentType(MediaType.APPLICATION_JSON)
                .content(exportJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    public void testUnauthenticatedCannotExportOrImport() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/export"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/projects/" + projectId + "/import")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
