package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "tester@example.com")
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    @Test
    void createTaskReturnsCreated() throws Exception {
        Project project = createProject("Roadmap");
        TaskRequest request = new TaskRequest("Draft milestones", "Q1 milestones", TaskStatus.IN_PROGRESS,
                LocalDate.of(2025, 3, 15));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Draft milestones"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createTaskWithBlankTitleReturnsBadRequest() throws Exception {
        Project project = createProject("Validation");
        TaskRequest request = new TaskRequest("", null, TaskStatus.TODO, null);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTaskForUnknownProjectReturnsNotFound() throws Exception {
        TaskRequest request = new TaskRequest("Ghost", null, TaskStatus.TODO, null);

        mockMvc.perform(post("/api/projects/999999/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void assignTaskSetsAssigneeEmail() throws Exception {
        Project project = createProject("Assignment");
        Task task = new Task(project, "Fix bug");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);

        AssigneeRequest request = new AssigneeRequest("engineer@example.com");

        mockMvc.perform(put("/api/tasks/" + saved.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeEmail").value("engineer@example.com"));
    }

    @Test
    void assignTaskWithInvalidEmailReturnsBadRequest() throws Exception {
        Project project = createProject("Assignment Invalid");
        Task saved = taskRepository.save(new Task(project, "Task X"));

        AssigneeRequest request = new AssigneeRequest("not-an-email");

        mockMvc.perform(put("/api/tasks/" + saved.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateTaskChangesStatus() throws Exception {
        Project project = createProject("Status Project");
        Task saved = taskRepository.save(new Task(project, "Old title"));

        TaskRequest request = new TaskRequest("New title", "Updated", TaskStatus.DONE, null);

        mockMvc.perform(put("/api/tasks/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void getTasksByProjectReturnsList() throws Exception {
        Project project = createProject("Listing");
        taskRepository.save(new Task(project, "Task One"));
        taskRepository.save(new Task(project, "Task Two"));

        mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").exists());
    }

    @Test
    void getUnknownTaskReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/tasks/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteTaskRemovesIt() throws Exception {
        Project project = createProject("Deletion");
        Task saved = taskRepository.save(new Task(project, "Delete me"));

        mockMvc.perform(delete("/api/tasks/" + saved.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + saved.getId()))
                .andExpect(status().isNotFound());
    }
}
