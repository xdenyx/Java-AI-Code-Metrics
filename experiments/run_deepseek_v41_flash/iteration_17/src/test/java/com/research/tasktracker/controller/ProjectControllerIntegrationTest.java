package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "tester@example.com", roles = "ADMIN")
class ProjectControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Test
    void createProjectReturnsCreated() throws Exception {
        ProjectRequest request = new ProjectRequest("Website Redesign", "Redesign the marketing site");

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Website Redesign"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void createProjectWithBlankNameReturnsBadRequest() throws Exception {
        ProjectRequest request = new ProjectRequest("", "no name");

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getProjectByIdReturnsProject() throws Exception {
        Project project = new Project("Mobile App", "Build the app");
        Project saved = projectRepository.save(project);

        mockMvc.perform(get("/api/projects/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.name").value("Mobile App"));
    }

    @Test
    void getUnknownProjectReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/projects/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateProjectChangesName() throws Exception {
        Project project = new Project("Old Name", "Old description");
        Project saved = projectRepository.save(project);

        ProjectRequest request = new ProjectRequest("New Name", "New description");

        mockMvc.perform(put("/api/projects/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.description").value("New description"));
    }

    @Test
    void deleteProjectRemovesIt() throws Exception {
        Project project = new Project("Temporary", "To be removed");
        Project saved = projectRepository.save(project);
        Long id = saved.getId();

        mockMvc.perform(delete("/api/projects/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void getAllProjectsReturnsList() throws Exception {
        projectRepository.save(new Project("Project A", "First"));
        projectRepository.save(new Project("Project B", "Second"));

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotCreateProjectReturnsForbidden() throws Exception {
        ProjectRequest request = new ProjectRequest("Denied", "Not allowed");

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotDeleteProjectReturnsForbidden() throws Exception {
        Project project = new Project("Protected", "Must remain");
        Project saved = projectRepository.save(project);

        mockMvc.perform(delete("/api/projects/" + saved.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCanReadProjects() throws Exception {
        projectRepository.save(new Project("Readable", "Visible to member"));

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotUpdateProjectReturnsForbidden() throws Exception {
        Project project = new Project("Locked", "Cannot edit");
        Project saved = projectRepository.save(project);
        ProjectRequest request = new ProjectRequest("Changed", "Changed");

        mockMvc.perform(put("/api/projects/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
