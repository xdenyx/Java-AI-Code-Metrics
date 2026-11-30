package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.NotificationRepository;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "notifier@example.com", roles = "ADMIN")
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    @Test
    void assignTaskPublishesEventAndCreatesNotification() throws Exception {
        Project project = createProject("Assign Project");
        Task task = taskRepository.save(new Task(project, "Fix bug"));

        mockMvc.perform(put("/api/tasks/" + task.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssigneeRequest("engineer@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeEmail").value("engineer@example.com"));

        List<Notification> notifications = notificationRepository.findAll();
        assertEquals(1, notifications.size());
        Notification n = notifications.get(0);
        assertEquals(NotificationType.TASK_ASSIGNED, n.getType());
        assertEquals("engineer@example.com", n.getRecipient());
        assertEquals(task.getId(), n.getTaskId());
        assertTrue(n.getMessage().contains("Fix bug"));
    }

    @Test
    void scanOverduePublishesEventsForOverdueTasksOnly() throws Exception {
        Project project = createProject("Overdue Project");

        Task overdue = new Task(project, "Late task");
        overdue.setStatus(TaskStatus.IN_PROGRESS);
        overdue.setDueDate(LocalDate.now().minusDays(3));
        overdue.setAssigneeEmail("dev@example.com");
        taskRepository.save(overdue);

        Task done = new Task(project, "Done task");
        done.setStatus(TaskStatus.DONE);
        done.setDueDate(LocalDate.now().minusDays(3));
        taskRepository.save(done);

        taskRepository.flush();

        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(1));

        List<Notification> notifications = notificationRepository.findAll();
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.TASK_OVERDUE, notifications.get(0).getType());
        assertEquals("dev@example.com", notifications.get(0).getRecipient());
        assertTrue(notifications.get(0).getMessage().contains("Late task"));
    }

    @Test
    void scanOverdueWithoutAssigneeUsesSystemRecipient() throws Exception {
        Project project = createProject("Orphan Overdue");
        Task overdue = new Task(project, "Nobody assigned");
        overdue.setStatus(TaskStatus.TODO);
        overdue.setDueDate(LocalDate.now().minusDays(2));
        taskRepository.save(overdue);
        taskRepository.flush();

        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(1));

        List<Notification> notifications = notificationRepository.findAll();
        assertEquals(1, notifications.size());
        assertEquals("system", notifications.get(0).getRecipient());
    }

    @Test
    void scanOverdueWithNoOverdueTasksCreatesNothing() throws Exception {
        Project project = createProject("Clean Project");
        Task future = new Task(project, "Future task");
        future.setStatus(TaskStatus.TODO);
        future.setDueDate(LocalDate.now().plusDays(2));
        taskRepository.save(future);
        taskRepository.flush();

        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(0));

        assertEquals(0, notificationRepository.findAll().size());
    }

    @Test
    void listNotificationsReturnsAll() throws Exception {
        Project project = createProject("List Project");
        Task task = taskRepository.save(new Task(project, "Task A"));

        mockMvc.perform(put("/api/tasks/" + task.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssigneeRequest("a@example.com"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("TASK_ASSIGNED"))
                .andExpect(jsonPath("$[0].recipient").value("a@example.com"));
    }

    @Test
    void listNotificationsFilteredByRecipient() throws Exception {
        Project project = createProject("Filter Project");
        Task task1 = taskRepository.save(new Task(project, "Task One"));
        Task task2 = taskRepository.save(new Task(project, "Task Two"));

        mockMvc.perform(put("/api/tasks/" + task1.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssigneeRequest("user1@example.com"))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/tasks/" + task2.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssigneeRequest("user2@example.com"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications").param("recipient", "user1@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].recipient").value("user1@example.com"));
    }

    @Test
    void listNotificationsFilteredByType() throws Exception {
        Project project = createProject("Type Project");
        Task task = taskRepository.save(new Task(project, "Overdue Task"));
        task.setStatus(TaskStatus.TODO);
        task.setDueDate(LocalDate.now().minusDays(1));
        taskRepository.save(task);
        taskRepository.flush();

        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications").param("type", "TASK_OVERDUE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("TASK_OVERDUE"));
    }

    @Test
    void getNotificationByIdReturnsNotification() throws Exception {
        Project project = createProject("Detail Project");
        Task task = taskRepository.save(new Task(project, "Detail Task"));

        mockMvc.perform(put("/api/tasks/" + task.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssigneeRequest("detail@example.com"))))
                .andExpect(status().isOk());

        Long notificationId = notificationRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/notifications/" + notificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notificationId))
                .andExpect(jsonPath("$.type").value("TASK_ASSIGNED"));
    }

    @Test
    void getUnknownNotificationReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/notifications/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listNotificationsWithInvalidTypeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/notifications").param("type", "UNKNOWN_TYPE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotTriggerOverdueScan() throws Exception {
        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCanReadNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotTriggerOverdueScan() throws Exception {
        mockMvc.perform(post("/api/notifications/scan-overdue"))
                .andExpect(status().isUnauthorized());
    }
}
