package com.research.tasktracker.event;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.SimulatedEmail;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.scheduler.OverdueTaskScheduler;
import com.research.tasktracker.service.AuditLogService;
import com.research.tasktracker.service.NotificationService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.SimulatedEmailService;
import com.research.tasktracker.service.TaskService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventNotificationListenerTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private NotificationRepository notificationRepository;

    @Test
    void taskService_assignTaskAndCreateOverdue_shouldPublishEvents() {
        TaskService taskService = new TaskService(taskRepository, projectService, auditLogService, eventPublisher);
        Project project = new Project("Notifications", "Desc");
        project.setId(1L);

        Task createdTask = new Task(
                project,
                "Urgent Fix",
                "Fix bug",
                TaskStatus.TODO,
                TaskPriority.URGENT,
                LocalDate.now().minusDays(2),
                "dev@team.com"
        );
        createdTask.setId(10L);

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.save(any(Task.class))).thenReturn(createdTask);

        taskService.createTask(1L, new TaskRequest(
                "Urgent Fix",
                "Fix bug",
                TaskStatus.TODO,
                TaskPriority.URGENT,
                LocalDate.now().minusDays(2),
                "dev@team.com"
        ));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());

        List<Object> publishedEvents = eventCaptor.getAllValues();
        assertTrue(publishedEvents.get(0) instanceof TaskAssignedEvent);
        assertTrue(publishedEvents.get(1) instanceof TaskOverdueEvent);

        TaskAssignedEvent assignedEvent = (TaskAssignedEvent) publishedEvents.get(0);
        assertEquals(10L, assignedEvent.getTaskId());
        assertEquals("dev@team.com", assignedEvent.getAssigneeEmail());

        TaskOverdueEvent overdueEvent = (TaskOverdueEvent) publishedEvents.get(1);
        assertEquals(10L, overdueEvent.getTaskId());
        assertEquals(TaskPriority.URGENT, overdueEvent.getPriority());
    }

    @Test
    void taskService_updateTaskAssignee_shouldOnlyPublishWhenAssigneeChanges() {
        TaskService taskService = new TaskService(taskRepository, projectService, auditLogService, eventPublisher);
        Project project = new Project("Proj", "Desc");
        project.setId(1L);

        Task existing = new Task(project, "Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(5), "alice@team.com");
        existing.setId(20L);

        when(taskRepository.findById(20L)).thenReturn(Optional.of(existing));
        when(taskRepository.save(existing)).thenReturn(existing);

        taskService.updateTask(20L, new TaskRequest("Task v2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(5), "ALICE@TEAM.COM"));
        verify(eventPublisher, never()).publishEvent(any());

        taskService.updateTask(20L, new TaskRequest("Task v2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(5), "bob@team.com"));
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(1)).publishEvent(captor.capture());
        assertTrue(captor.getValue() instanceof TaskAssignedEvent);
        assertEquals("bob@team.com", ((TaskAssignedEvent) captor.getValue()).getAssigneeEmail());
    }

    @Test
    void taskService_checkAndNotifyOverdueTasks_shouldPublishOverdueEventsForMatchingTasks() {
        TaskService taskService = new TaskService(taskRepository, projectService, auditLogService, eventPublisher);
        Project project = new Project("Proj", "Desc");
        project.setId(2L);
        LocalDate referenceDate = LocalDate.of(2026, 6, 15);

        Task t1 = new Task(project, "Late Task 1", null, TaskStatus.TODO, TaskPriority.HIGH, LocalDate.of(2026, 6, 10), "alice@team.com");
        t1.setId(101L);
        Task t2 = new Task(project, "Late Task 2", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW, LocalDate.of(2026, 6, 12), null);
        t2.setId(102L);

        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Sort.class)))
                .thenReturn(java.util.Arrays.asList(t1, t2));

        int count = taskService.checkAndNotifyOverdueTasks(referenceDate);

        assertEquals(2, count);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        assertTrue(captor.getAllValues().get(0) instanceof TaskOverdueEvent);
        assertTrue(captor.getAllValues().get(1) instanceof TaskOverdueEvent);
    }

    @Test
    void emailNotificationListener_shouldDispatchSimulatedEmailsAndSkipUnassignedOverdue() {
        SimulatedEmailService emailService = new SimulatedEmailService();
        EmailNotificationListener listener = new EmailNotificationListener(emailService);

        TaskAssignedEvent assignedEvent = new TaskAssignedEvent(
                this, 10L, 1L, "Setup CI", "alice@team.com", LocalDate.of(2026, 7, 1), TaskPriority.HIGH, LocalDateTime.now()
        );
        listener.handleTaskAssigned(assignedEvent);

        TaskOverdueEvent assignedOverdueEvent = new TaskOverdueEvent(
                this, 11L, 1L, "Fix Prod", LocalDate.of(2026, 6, 1), "bob@team.com", TaskPriority.URGENT, TaskStatus.IN_PROGRESS, LocalDateTime.now()
        );
        listener.handleTaskOverdue(assignedOverdueEvent);

        TaskOverdueEvent unassignedOverdueEvent = new TaskOverdueEvent(
                this, 12L, 1L, "Orphan Overdue", LocalDate.of(2026, 6, 1), null, TaskPriority.LOW, TaskStatus.TODO, LocalDateTime.now()
        );
        listener.handleTaskOverdue(unassignedOverdueEvent);

        List<SimulatedEmail> sent = emailService.getSentEmails();
        assertEquals(2, sent.size());
        assertEquals("alice@team.com", sent.get(0).getRecipient());
        assertEquals("TASK_ASSIGNED", sent.get(0).getEventType());
        assertTrue(sent.get(0).getSubject().contains("Setup CI"));

        assertEquals("bob@team.com", sent.get(1).getRecipient());
        assertEquals("TASK_OVERDUE", sent.get(1).getEventType());
        assertTrue(sent.get(1).getBody().contains("2026-06-01"));

        assertEquals(1, emailService.getSentEmailsForRecipient("ALICE@TEAM.COM").size());
        assertThrows(IllegalArgumentException.class, () -> emailService.sendEmail(" ", "Sub", "Body", "TEST", 1L));
    }

    @Test
    void inAppNotificationListener_shouldStoreNotificationsViaNotificationService() {
        NotificationService mockNotificationService = mock(NotificationService.class);
        InAppNotificationListener listener = new InAppNotificationListener(mockNotificationService);

        TaskAssignedEvent assignedEvent = new TaskAssignedEvent(
                this, 5L, 2L, "Implement Search", "carol@team.com", LocalDate.of(2026, 8, 10), TaskPriority.MEDIUM, LocalDateTime.now()
        );
        listener.handleTaskAssigned(assignedEvent);

        verify(mockNotificationService).createNotification(
                eq(5L),
                eq(2L),
                eq("carol@team.com"),
                eq(NotificationType.TASK_ASSIGNED),
                contains("Implement Search"),
                contains("carol@team.com")
        );

        TaskOverdueEvent overdueEvent = new TaskOverdueEvent(
                this, 6L, 2L, "Missed Deadline", LocalDate.of(2026, 5, 1), null, TaskPriority.HIGH, TaskStatus.TODO, LocalDateTime.now()
        );
        listener.handleTaskOverdue(overdueEvent);

        verify(mockNotificationService).createNotification(
                eq(6L),
                eq(2L),
                eq(null),
                eq(NotificationType.TASK_OVERDUE),
                contains("Missed Deadline"),
                contains("2026-05-01")
        );
    }

    @Test
    void notificationService_crudOwnershipAndValidationRules() {
        NotificationService service = new NotificationService(notificationRepository);
        Notification n = new Notification(5L, 1L, "alice@team.com", NotificationType.TASK_ASSIGNED, "Title", "Message");
        n.setId(42L);
        n.setCreatedAt(LocalDateTime.now());

        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification saved = inv.getArgument(0);
            saved.setId(42L);
            if (saved.getCreatedAt() == null) {
                saved.setCreatedAt(LocalDateTime.now());
            }
            return saved;
        });

        NotificationResponse created = service.createNotification(5L, 1L, "alice@team.com", NotificationType.TASK_ASSIGNED, "Title", "Message");
        assertEquals(42L, created.getId());
        assertFalse(created.isRead());

        when(notificationRepository.findById(42L)).thenReturn(Optional.of(n));
        assertThrows(AccessDeniedException.class, () -> service.getNotificationById(42L, "bob@team.com", false));
        assertThrows(AccessDeniedException.class, () -> service.markAsRead(42L, "bob@team.com", false));

        NotificationResponse marked = service.markAsRead(42L, "ALICE@TEAM.COM", false);
        assertTrue(marked.isRead());
        assertNotNull(marked.getReadAt());

        when(notificationRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getNotificationById(999L, "admin@team.com", true));

        assertThrows(IllegalArgumentException.class, () -> service.searchNotifications(null, null, null, null, PageRequest.of(0, 101)));
        assertThrows(IllegalArgumentException.class, () -> service.searchNotifications(null, null, null, null, PageRequest.of(0, 10, Sort.by("unknownField"))));

        when(notificationRepository.findAll(ArgumentMatchers.<Specification<Notification>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(n), PageRequest.of(0, 20), 1));
        PagedResponse<NotificationResponse> myPage = service.getMyNotifications("alice@team.com", null, null, null);
        assertEquals(1, myPage.getTotalElements());
    }

    @Test
    void overdueTaskScheduler_shouldInvokeTaskServiceCheck() {
        TaskService mockTaskService = mock(TaskService.class);
        OverdueTaskScheduler scheduler = new OverdueTaskScheduler(mockTaskService);

        scheduler.checkOverdueTasks();

        verify(mockTaskService).checkAndNotifyOverdueTasks();
    }
}
