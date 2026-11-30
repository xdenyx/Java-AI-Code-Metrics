package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    public void testCreateProjectSuccess() throws Exception {
        ProjectRequest request = new ProjectRequest("Project Alpha", "Initial setup project");

        mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Project Alpha")))
                .andExpect(jsonPath("$.description", is("Initial setup project")))
                .andExpect(jsonPath("$.id").isNumber());
    }

    @Test
    public void testCreateProjectValidationFailure() throws Exception {
        ProjectRequest request = new ProjectRequest("", "Invalid project with empty name");

        mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testGetProjectById() throws Exception {
        ProjectRequest request = new ProjectRequest("Project Beta", "Beta test project");
        String createResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(createResponse, "$.id");
        Long projectId = idNumber.longValue();

        mockMvc.perform(get("/api/projects/" + projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(projectId.intValue())))
                .andExpect(jsonPath("$.name", is("Project Beta")));
    }

    @Test
    public void testGetProjectNotFound() throws Exception {
        mockMvc.perform(get("/api/projects/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testUpdateProject() throws Exception {
        ProjectRequest initial = new ProjectRequest("Original Name", "Original Description");
        String createResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(initial)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(createResponse, "$.id");
        Long projectId = idNumber.longValue();

        ProjectRequest updated = new ProjectRequest("Updated Name", "Updated Description");
        mockMvc.perform(put("/api/projects/" + projectId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Updated Name")))
                .andExpect(jsonPath("$.description", is("Updated Description")));
    }

    @Test
    public void testDeleteProject() throws Exception {
        ProjectRequest request = new ProjectRequest("To Be Deleted", "Description");
        String createResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(createResponse, "$.id");
        Long projectId = idNumber.longValue();

        mockMvc.perform(delete("/api/projects/" + projectId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testGetAllProjects() throws Exception {
        ProjectRequest p1 = new ProjectRequest("List P1", "Desc 1");
        ProjectRequest p2 = new ProjectRequest("List P2", "Desc 2");
        mockMvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(p1)));
        mockMvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(p2)));

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)));
    }
}
