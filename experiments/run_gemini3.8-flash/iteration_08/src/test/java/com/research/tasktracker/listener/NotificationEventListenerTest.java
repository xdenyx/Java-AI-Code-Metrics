package com.research.tasktracker.listener;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.service.EmailDispatchSimulationService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class NotificationEventListenerTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EmailDispatchSimulationService emailDispatchService;

    private Long projectId;

    @BeforeEach
    public void setup() {
        emailDispatchService.clear();
        notificationRepository.deleteAll();
        ProjectResponse project = projectService.createProject(new ProjectRequest("Notification Test Project", "Testing event listeners"));
        this.projectId = project.getId();
    }

    @Test
    public void testTaskCreationWithAssigneeDispatchesEmailAndStoresNotification() {
        TaskRequest request = new TaskRequest(
                "Assigned on Create",
                "Testing event dispatch on creation",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now().plusDays(3),
                "assigned_dev@example.com"
        );

        TaskResponse created = taskService.createTask(projectId, request);

        List<Notification> notifications = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("assigned_dev@example.com");
        assertEquals(1, notifications.size());
        Notification notif = notifications.get(0);
        assertEquals("TASK_ASSIGNED", notif.getType());
        assertEquals(created.getId(), notif.getRelatedTaskId());
        assertFalse(notif.isRead());
        assertTrue(notif.getTitle().contains("Assigned on Create"));

        List<EmailDispatchSimulationService.DispatchedEmail> emails = emailDispatchService.getDispatchedEmailsForRecipient("assigned_dev@example.com");
        assertEquals(1, emails.size());
        assertTrue(emails.get(0).getSubject().contains("Assigned on Create"));
    }

    @Test
    public void testAssignTaskEndpointDispatchesEventAndStoresNotification() {
        TaskRequest request = new TaskRequest(
                "Initially Unassigned",
                "Will be assigned via assignTask",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.now().plusDays(2),
                null
        );
        TaskResponse created = taskService.createTask(projectId, request);
        assertEquals(0, notificationRepository.count());
        assertEquals(0, emailDispatchService.getAllDispatchedEmails().size());

        taskService.assignTask(created.getId(), new AssignTaskRequest("new_assignee@example.com"));

        List<Notification> notifications = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("new_assignee@example.com");
        assertEquals(1, notifications.size());
        assertEquals("TASK_ASSIGNED", notifications.get(0).getType());

        List<EmailDispatchSimulationService.DispatchedEmail> emails = emailDispatchService.getDispatchedEmailsForRecipient("new_assignee@example.com");
        assertEquals(1, emails.size());
    }

    @Test
    public void testOverdueTaskScanDispatchesOverdueEvents() {
        TaskRequest overdueRequest = new TaskRequest(
                "Late Task",
                "This task has passed its due date",
                TaskStatus.TODO,
                TaskPriority.URGENT,
                LocalDate.now().minusDays(3),
                "late_assignee@example.com"
        );
        taskService.createTask(projectId, overdueRequest);

        emailDispatchService.clear();
        notificationRepository.deleteAll();

        List<TaskResponse> notified = taskService.checkAndNotifyOverdueTasks();
        assertEquals(1, notified.size());
        assertEquals("Late Task", notified.get(0).getTitle());

        List<Notification> notifications = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("late_assignee@example.com");
        assertEquals(1, notifications.size());
        Notification notif = notifications.get(0);
        assertEquals("TASK_OVERDUE", notif.getType());
        assertTrue(notif.getTitle().contains("Task Overdue"));

        List<EmailDispatchSimulationService.DispatchedEmail> emails = emailDispatchService.getDispatchedEmailsForRecipient("late_assignee@example.com");
        assertEquals(1, emails.size());
        assertTrue(emails.get(0).getSubject().contains("Task Overdue"));
    }
}
