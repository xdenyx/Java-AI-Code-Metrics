package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Task Test Project", "For task testing");
        String projectResponse = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(projectResponse, "$.id");
        this.projectId = idNumber.longValue();
    }

    @Test
    public void testCreateTaskSuccess() throws Exception {
        TaskRequest request = new TaskRequest(
                "Implement Login",
                "User authentication flow",
                TaskStatus.TODO,
                LocalDate.of(2025, 12, 31),
                "dev@example.com"
        );

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Implement Login")))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.status", is("TODO")))
                .andExpect(jsonPath("$.assigneeEmail", is("dev@example.com")));
    }

    @Test
    public void testCreateTaskValidationFailure() throws Exception {
        TaskRequest request = new TaskRequest(
                "",
                "No title task",
                TaskStatus.TODO,
                null,
                "invalid-email"
        );

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testGetTasksByProjectId() throws Exception {
        TaskRequest t1 = new TaskRequest("Task 1", "Desc 1", TaskStatus.TODO, null, null);
        TaskRequest t2 = new TaskRequest("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, null, null);

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    public void testUpdateTask() throws Exception {
        TaskRequest request = new TaskRequest("Initial Task", "Desc", TaskStatus.TODO, null, null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        TaskRequest updateRequest = new TaskRequest(
                "Updated Task Title",
                "Updated Desc",
                TaskStatus.DONE,
                LocalDate.of(2025, 6, 30),
                "lead@example.com"
        );

        mockMvc.perform(put("/api/tasks/" + taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Updated Task Title")))
                .andExpect(jsonPath("$.status", is("DONE")))
                .andExpect(jsonPath("$.assigneeEmail", is("lead@example.com")));
    }

    @Test
    public void testAssignTask() throws Exception {
        TaskRequest request = new TaskRequest("Assign Me", "Task for assignment", TaskStatus.TODO, null, null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        AssignTaskRequest assignRequest = new AssignTaskRequest("newassignee@example.com");

        mockMvc.perform(patch("/api/tasks/" + taskId + "/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeEmail", is("newassignee@example.com")));
    }

    @Test
    public void testDeleteTask() throws Exception {
        TaskRequest request = new TaskRequest("Delete Me", "Will be deleted", TaskStatus.TODO, null, null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId))
                .andExpect(status().isNotFound());
    }
}
