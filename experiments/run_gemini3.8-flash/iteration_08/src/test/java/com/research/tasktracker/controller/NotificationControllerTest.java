package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.ProjectRequest;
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
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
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
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Notification Web Project", "Desc");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number idNumber = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = idNumber.longValue();
    }

    @Test
    public void testNotificationGeneratedOnAssignAndMarkAsRead() throws Exception {
        TaskRequest taskReq = new TaskRequest("Controller Assign Test", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(2), null);
        String taskRes = mockMvc.perform(post(("/api/projectsText/" + projectId + "/tasks").replace("projectsText", "projects"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number taskIdNum = com.jayway.jsonpath.JsonPath.read(taskRes, "$.id");
        Long taskId = taskIdNum.longValue();

        AssignTaskRequest assignReq = new AssignTaskRequest("worker@example.com");
        mockMvc.perform(put("/api/tasks/" + taskId + "/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk());

        String notifRes = mockMvc.perform(get("/api/notifications")
                .param("recipientEmail", "worker@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].read", is(false)))
                .andExpect(jsonPath("$[0].type", is("TASK_ASSIGNED")))
                .andReturn().getResponse().getContentAsString();

        Number notifIdNum = com.jayway.jsonpath.JsonPath.read(notifRes, "$[0].id");
        Long notifId = notifIdNum.longValue();

        mockMvc.perform(patch("/api/notifications/" + notifId + "/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read", is(true)));

        mockMvc.perform(get("/api/notifications")
                .param("recipientEmail", "worker@example.com")
                .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    public void testTriggerOverdueGeneratesNotificationsAndEmails() throws Exception {
        TaskRequest overdueTask = new TaskRequest("Controller Overdue Task", "Desc", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().minusDays(2), "overdue_user@example.com");
        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(overdueTask)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/notifications/trigger-overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$[0].title", is("Controller Overdue Task")));

        mockMvc.perform(get("/api/notifications")
                .param("recipientEmail", "overdue_user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/notifications/emails")
                .param("recipient", "overdue_user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)));
    }

    @Test
    public void testMarkAsReadNonExistentNotificationReturns404() throws Exception {
        mockMvc.perform(patch("/api/notifications/999999/read"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
