package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ShiftDeadlineRequest;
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

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskPriorityAndOverdueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Controller Priority Project", "Testing endpoints");
        String projectResponse = mockMvc.perform(post("/api/projects")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("admin@example.com").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(projectResponse, "$.id");
        this.projectId = idNumber.longValue();
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testCreateTaskWithPriorityAndOverdueCheck() throws Exception {
        TaskRequest request = new TaskRequest(
                "Urgent Critical Bug",
                "Server crash fix",
                TaskStatus.TODO,
                TaskPriority.URGENT,
                LocalDate.now().plusDays(2),
                "bugfixer@example.com"
        );

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority", is("URGENT")))
                .andExpect(jsonPath("$.overdue", is(false)));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testSearchTasksByPriority() throws Exception {
        TaskRequest t1 = new TaskRequest("Task Low", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(5), null);
        TaskRequest t2 = new TaskRequest("Task Urgent", "Desc", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().plusDays(1), null);

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(t1))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(t2))).andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks")
                .param("priority", "URGENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].title", is("Task Urgent")))
                .andExpect(jsonPath("$.content[0].priority", is("URGENT")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testOverdueTasksEndpoint() throws Exception {
        TaskRequest overdueTask = new TaskRequest("Overdue Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().minusDays(3), null);
        TaskRequest activeTask = new TaskRequest("Active Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(3), null);

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(overdueTask))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(activeTask))).andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].title", is("Overdue Task")))
                .andExpect(jsonPath("$[0].overdue", is(true)));

        mockMvc.perform(get("/api/projects/" + projectId + "/tasks/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].title", is("Overdue Task")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testSearchTasksFilterByOverdue() throws Exception {
        TaskRequest overdueTask = new TaskRequest("Past Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().minusDays(2), null);
        TaskRequest futureTask = new TaskRequest("Future Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(4), null);

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(overdueTask))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(futureTask))).andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks")
                .param("overdue", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].overdue", is(true)));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testShiftDeadlineSuccess() throws Exception {
        TaskRequest task = new TaskRequest("Task For Shift", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(task)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        LocalDate newDeadline = LocalDate.now().plusDays(10);
        ShiftDeadlineRequest shiftReq = new ShiftDeadlineRequest(newDeadline);

        mockMvc.perform(patch("/api/tasks/" + taskId + "/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shiftReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate", is(newDeadline.toString())));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testShiftDeadlineRejectPastDateReturns400() throws Exception {
        TaskRequest task = new TaskRequest("Task Reject Past", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(task)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        ShiftDeadlineRequest shiftReq = new ShiftDeadlineRequest(LocalDate.now().minusDays(1));

        mockMvc.perform(patch("/api/tasks/" + taskId + "/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shiftReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Cannot shift deadline to a date in the past")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testShiftDeadlineRejectCompletedTaskReturns400() throws Exception {
        TaskRequest task = new TaskRequest("Completed Task", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null);
        String response = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(task)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(response, "$.id");
        Long taskId = idNumber.longValue();

        ShiftDeadlineRequest shiftReq = new ShiftDeadlineRequest(LocalDate.now().plusDays(10));

        mockMvc.perform(put("/api/tasks/" + taskId + "/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shiftReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Cannot shift deadline for a completed task")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testShiftDeadlineNonExistentTaskReturns404() throws Exception {
        ShiftDeadlineRequest shiftReq = new ShiftDeadlineRequest(LocalDate.now().plusDays(5));

        mockMvc.perform(patch("/api/tasks/999999/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shiftReq)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testShiftDeadlineUnauthenticatedReturns401() throws Exception {
        ShiftDeadlineRequest shiftReq = new ShiftDeadlineRequest(LocalDate.now().plusDays(5));

        mockMvc.perform(patch("/api/tasks/1/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shiftReq)))
                .andExpect(status().isUnauthorized());
    }
}
