package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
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
@WithMockUser(username = "labeler@example.com", roles = "MEMBER")
class LabelControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title) {
        return taskRepository.save(new Task(project, title));
    }

    private Label createLabel(Project project, String name, String color) {
        Label label = new Label();
        label.setProject(project);
        label.setName(name);
        label.setColor(color);
        return labelRepository.save(label);
    }

    private void assign(Task task, Label label) {
        task.getLabels().add(label);
        taskRepository.save(task);
    }

    @Test
    void createLabelReturnsCreated() throws Exception {
        Project project = createProject("Labels");
        LabelRequest request = new LabelRequest("Backend", "#00FF00");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Backend"))
                .andExpect(jsonPath("$.color").value("#00FF00"))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createLabelWithBlankNameReturnsBadRequest() throws Exception {
        Project project = createProject("Labels");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("   ", "#00FF00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createLabelWithInvalidColorReturnsBadRequest() throws Exception {
        Project project = createProject("Labels");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("Backend", "#GGGGGG"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createDuplicateLabelNameReturnsBadRequest() throws Exception {
        Project project = createProject("Labels");
        createLabel(project, "Backend", "#111111");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("backend", "#222222"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createLabelForUnknownProjectReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/projects/999999/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("Backend", "#111111"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listLabelsForProjectReturnsLabels() throws Exception {
        Project project = createProject("Labels");
        createLabel(project, "Alpha", "#111111");
        createLabel(project, "Beta", "#222222");

        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[1].name").value("Beta"));
    }

    @Test
    void updateLabelChangesNameAndColor() throws Exception {
        Project project = createProject("Labels");
        Label label = createLabel(project, "Old", "#111111");

        mockMvc.perform(put("/api/labels/" + label.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("New", "#222222"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"))
                .andExpect(jsonPath("$.color").value("#222222"));
    }

    @Test
    void updateUnknownLabelReturnsNotFound() throws Exception {
        mockMvc.perform(put("/api/labels/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("New", "#222222"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deleteLabelRemovesItAndTaskAssociations() throws Exception {
        Project project = createProject("Labels");
        Label label = createLabel(project, "Temp", "#333333");
        Task task = createTask(project, "Task");
        assign(task, label);
        taskRepository.flush();

        mockMvc.perform(delete("/api/labels/" + label.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/labels/" + label.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void addLabelToTaskAndListLabels() throws Exception {
        Project project = createProject("Labels");
        Label label = createLabel(project, "Backend", "#101010");
        Task task = createTask(project, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/labels/" + label.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labels[0].id").value(label.getId()))
                .andExpect(jsonPath("$.labels[0].name").value("Backend"));

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Backend"));
    }

    @Test
    void addLabelFromDifferentProjectReturnsBadRequest() throws Exception {
        Project projectA = createProject("A");
        Project projectB = createProject("B");
        Label label = createLabel(projectA, "Backend", "#101010");
        Task task = createTask(projectB, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/labels/" + label.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void addUnknownLabelReturnsNotFound() throws Exception {
        Project project = createProject("Labels");
        Task task = createTask(project, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/labels/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void removeLabelFromTaskReturnsNoContent() throws Exception {
        Project project = createProject("Labels");
        Label label = createLabel(project, "Backend", "#101010");
        Task task = createTask(project, "Task");
        assign(task, label);
        taskRepository.flush();

        mockMvc.perform(delete("/api/tasks/" + task.getId() + "/labels/" + label.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void removeMissingLabelFromTaskReturnsNotFound() throws Exception {
        Project project = createProject("Labels");
        Label label = createLabel(project, "Backend", "#101010");
        Task task = createTask(project, "Task");

        mockMvc.perform(delete("/api/tasks/" + task.getId() + "/labels/" + label.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void searchByAnyLabelReturnsMatchingTasks() throws Exception {
        Project project = createProject("Search");
        Label alpha = createLabel(project, "Alpha", "#111111");
        Label beta = createLabel(project, "Beta", "#222222");
        Task t1 = createTask(project, "Task A");
        Task t2 = createTask(project, "Task B");
        createTask(project, "Task C");
        assign(t1, alpha);
        assign(t2, beta);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search")
                        .param("labelIds", alpha.getId().toString())
                        .param("labelIds", beta.getId().toString())
                        .param("labelMode", "OR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void searchByAllLabelsRequiresEveryLabel() throws Exception {
        Project project = createProject("Search");
        Label alpha = createLabel(project, "Alpha", "#111111");
        Label beta = createLabel(project, "Beta", "#222222");
        Task both = createTask(project, "Both");
        Task onlyAlpha = createTask(project, "Only Alpha");
        Task onlyBeta = createTask(project, "Only Beta");
        assign(both, alpha);
        assign(both, beta);
        assign(onlyAlpha, alpha);
        assign(onlyBeta, beta);
        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/search")
                        .param("labelIds", alpha.getId().toString())
                        .param("labelIds", beta.getId().toString())
                        .param("labelMode", "AND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(both.getId()));
    }

    @Test
    void searchWithInvalidLabelModeReturnsBadRequest() throws Exception {
        Project project = createProject("Search");
        Label alpha = createLabel(project, "Alpha", "#111111");

        mockMvc.perform(get("/api/tasks/search")
                        .param("labelIds", alpha.getId().toString())
                        .param("labelMode", "XOR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void labelUsageStatsReturnCounts() throws Exception {
        Project project = createProject("Usage");
        Label alpha = createLabel(project, "Alpha", "#111111");
        Label beta = createLabel(project, "Beta", "#222222");
        Task t1 = createTask(project, "T1");
        Task t2 = createTask(project, "T2");
        Task t3 = createTask(project, "T3");
        assign(t1, alpha);
        assign(t2, alpha);
        assign(t3, beta);
        taskRepository.flush();

        mockMvc.perform(get("/api/projects/" + project.getId() + "/labels/usage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[0].taskCount").value(2))
                .andExpect(jsonPath("$[1].name").value("Beta"))
                .andExpect(jsonPath("$[1].taskCount").value(1));

        mockMvc.perform(get("/api/labels/" + alpha.getId() + "/usage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelId").value(alpha.getId()))
                .andExpect(jsonPath("$.taskCount").value(2));
    }

    @Test
    void nonMemberCannotCreateLabel() throws Exception {
        Project project = createProject("Private");
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail("owner@example.com");
        membership.setRole(ProjectRole.OWNER);
        membershipRepository.save(membership);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LabelRequest("Backend", "#111111"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListLabels() throws Exception {
        mockMvc.perform(get("/api/projects/1/labels"))
                .andExpect(status().isUnauthorized());
    }
}
