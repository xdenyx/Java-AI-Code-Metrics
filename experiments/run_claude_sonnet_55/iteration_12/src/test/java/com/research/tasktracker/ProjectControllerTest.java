package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "tester", roles = "ADMIN")
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @BeforeEach
    void cleanUp() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
    }

    private long createProject(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"desc\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void createProjectReturns201() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alpha\",\"description\":\"First\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Alpha"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void createProjectWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"description\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getProjectReturns200() throws Exception {
        long id = createProject("Beta");
        mockMvc.perform(get("/api/projects/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Beta"));
    }

    @Test
    void getMissingProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listProjectsReturnsAll() throws Exception {
        createProject("One");
        createProject("Two");
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void updateProjectReturns200() throws Exception {
        long id = createProject("Old");
        mockMvc.perform(put("/api/projects/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\",\"description\":\"changed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"))
                .andExpect(jsonPath("$.description").value("changed"));
    }

    @Test
    void updateMissingProjectReturns404() throws Exception {
        mockMvc.perform(put("/api/projects/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteProjectThenGetReturns404() throws Exception {
        long id = createProject("Temp");
        mockMvc.perform(delete("/api/projects/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteMissingProjectReturns404() throws Exception {
        mockMvc.perform(delete("/api/projects/99999"))
                .andExpect(status().isNotFound());
    }
}
