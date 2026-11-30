package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.notification.SimulatedEmail;
import com.research.tasktracker.notification.SimulatedEmailService;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = "ADMIN")
class NotificationEventTest {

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

    @Autowired
    private SimulatedEmailService emailService;

    @Autowired
    private ApplicationEventPublisher publisher;

    private Project project;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        emailService.clear();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
    }

    private Task saveTask(String title, TaskStatus status, LocalDate due, String assignee) {
        Task t = new Task();
        t.setProject(project);
        t.setTitle(title);
        t.setStatus(status);
        t.setDueDate(due);
        t.setAssigneeEmail(assignee);
        return taskRepository.save(t);
    }

    private void assign(long taskId, String email) throws Exception {
        mockMvc.perform(put("/api/tasks/" + taskId + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void assigningTaskTriggersEmailAndInAppListeners() throws Exception {
        Task t = saveTask("Write", TaskStatus.TODO, null, null);
        assign(t.getId(), "bob@example.com");

        List<SimulatedEmail> sent = emailService.getSent();
        assertEquals(1, sent.size());
        assertEquals("bob@example.com", sent.get(0).getTo());
        assertTrue(sent.get(0).getSubject().contains("Write"));

        List<Notification> stored = notificationRepository.findAll();
        assertEquals(1, stored.size());
        assertEquals(NotificationType.ASSIGNED, stored.get(0).getType());
        assertEquals("bob@example.com", stored.get(0).getRecipient());
        assertEquals(t.getId(), stored.get(0).getTaskId());
        assertFalse(stored.get(0).isRead());
    }

    @Test
    void failedAssignmentPublishesNothing() throws Exception {
        mockMvc.perform(put("/api/tasks/99999/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\"}"))
                .andExpect(status().isNotFound());
        Task t = saveTask("X", TaskStatus.TODO, null, null);
        mockMvc.perform(put("/api/tasks/" + t.getId() + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, emailService.getSent().size());
        assertEquals(0, notificationRepository.count());
    }

    @Test
    void notifyOverdueOnlyForOverdueAssignedTasks() throws Exception {
        LocalDate past = LocalDate.now().minusDays(3);
        saveTask("Late assigned", TaskStatus.TODO, past, "a@example.com");
        saveTask("Late unassigned", TaskStatus.TODO, past, null);
        saveTask("Done", TaskStatus.DONE, past, "b@example.com");
        saveTask("Future", TaskStatus.TODO, LocalDate.now().plusDays(3), "c@example.com");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks/overdue/notify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notified").value(1));

        assertEquals(1, emailService.getSent().size());
        assertEquals("a@example.com", emailService.getSent().get(0).getTo());
        List<Notification> stored = notificationRepository.findAll();
        assertEquals(1, stored.size());
        assertEquals(NotificationType.OVERDUE, stored.get(0).getType());
    }

    @Test
    void notifyOverdueMissingProjectIs404() throws Exception {
        mockMvc.perform(post("/api/projects/99999/tasks/overdue/notify"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCannotTriggerOverdueNotifications() throws Exception {
        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks/overdue/notify"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCannotReadEmailOutbox() throws Exception {
        mockMvc.perform(get("/api/admin/notifications/emails"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications").param("email", "a@b.com"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanReadEmailOutbox() throws Exception {
        Task t = saveTask("Mail", TaskStatus.TODO, null, null);
        assign(t.getId(), "bob@example.com");
        mockMvc.perform(get("/api/admin/notifications/emails"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].to").value("bob@example.com"));
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCanListFilterAndMarkRead() throws Exception {
        Task t1 = saveTask("One", TaskStatus.TODO, null, null);
        Task t2 = saveTask("Two", TaskStatus.TODO, null, null);
        assign(t1.getId(), "bob@example.com");
        assign(t2.getId(), "bob@example.com");
        assign(t2.getId(), "other@example.com");

        String res = mockMvc.perform(get("/api/notifications").param("email", "bob@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].read").value(false))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(res).get(0).get("id").asLong();

        mockMvc.perform(put("/api/notifications/" + id + "/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/notifications").param("email", "bob@example.com")
                        .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void listWithInvalidOrMissingEmailIs400() throws Exception {
        mockMvc.perform(get("/api/notifications").param("email", "nope"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void markReadMissingNotificationIs404() throws Exception {
        mockMvc.perform(put("/api/notifications/99999/read"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listenersReactToDirectlyPublishedEvents() {
        publisher.publishEvent(new TaskAssignedEvent(1L, 2L, "Direct", "d@example.com"));
        publisher.publishEvent(new TaskOverdueEvent(1L, 2L, "Direct", "d@example.com",
                LocalDate.of(2020, 1, 1)));
        assertEquals(2, emailService.getSent().size());
        assertEquals(2, notificationRepository.count());
    }

    @Test
    void serviceNotifyOverdueSkipsBlankAssignee() {
        saveTask("Blank", TaskStatus.TODO, LocalDate.now().minusDays(1), "  ");
        assertEquals(0, taskNotifyCount());
    }

    private int taskNotifyCount() {
        TaskRepository repo = Mockito.mock(TaskRepository.class);
        ProjectService ps = Mockito.mock(ProjectService.class);
        TaskService svc = new TaskService(repo, ps, Mockito.mock(AuditService.class));
        ApplicationEventPublisher pub = Mockito.mock(ApplicationEventPublisher.class);
        svc.setEventPublisher(pub);
        Task t = new Task();
        t.setId(1L);
        t.setTitle("Blank");
        t.setAssigneeEmail("  ");
        Mockito.when(repo.findByProjectIdAndDueDateBeforeAndStatusNotOrderByDueDateAscIdAsc(
                Mockito.eq(1L), Mockito.any(LocalDate.class), Mockito.eq(TaskStatus.DONE)))
                .thenReturn(java.util.Collections.singletonList(t));
        int count = svc.notifyOverdue(1L);
        Mockito.verifyNoInteractions(pub);
        return count;
    }

    @Test
    void serviceAssignPublishesEventWithMockPublisher() {
        TaskRepository repo = Mockito.mock(TaskRepository.class);
        TaskService svc = new TaskService(repo, Mockito.mock(ProjectService.class),
                Mockito.mock(AuditService.class));
        ApplicationEventPublisher pub = Mockito.mock(ApplicationEventPublisher.class);
        svc.setEventPublisher(pub);
        Project p = new Project();
        p.setId(7L);
        Task t = new Task();
        t.setId(5L);
        t.setProject(p);
        t.setTitle("T");
        Mockito.when(repo.findById(5L)).thenReturn(Optional.of(t));
        Mockito.when(repo.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        svc.assign(5L, "z@example.com");

        ArgumentCaptor<TaskAssignedEvent> captor = ArgumentCaptor.forClass(TaskAssignedEvent.class);
        Mockito.verify(pub).publishEvent(captor.capture());
        assertEquals(5L, captor.getValue().getTaskId().longValue());
        assertEquals(7L, captor.getValue().getProjectId().longValue());
        assertEquals("z@example.com", captor.getValue().getAssigneeEmail());
    }

    @Test
    void serviceWorksWithoutPublisher() {
        TaskRepository repo = Mockito.mock(TaskRepository.class);
        TaskService svc = new TaskService(repo, Mockito.mock(ProjectService.class),
                Mockito.mock(AuditService.class));
        Project p = new Project();
        p.setId(7L);
        Task t = new Task();
        t.setId(5L);
        t.setProject(p);
        Mockito.when(repo.findById(5L)).thenReturn(Optional.of(t));
        Mockito.when(repo.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        assertEquals("z@example.com", svc.assign(5L, "z@example.com").getAssigneeEmail());
    }
}
