package com.research.tasktracker.listener;

import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.event.TaskAssignedEvent;
import com.research.tasktracker.model.event.TaskOverdueEvent;
import com.research.tasktracker.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationEventListener listener;

    @Test
    void onTaskAssignedStoresNotificationForAssignee() {
        listener.onTaskAssigned(new TaskAssignedEvent(10L, "Fix bug", "dev@example.com"));

        verify(notificationService).store(
                eq(NotificationType.TASK_ASSIGNED),
                eq("dev@example.com"),
                contains("Fix bug"),
                eq(10L));
    }

    @Test
    void onTaskOverdueStoresNotificationForAssignedUser() {
        listener.onTaskOverdue(new TaskOverdueEvent(11L, "Ship release", LocalDate.now().minusDays(2),
                "engineer@example.com"));

        verify(notificationService).store(
                eq(NotificationType.TASK_OVERDUE),
                eq("engineer@example.com"),
                contains("Ship release"),
                eq(11L));
    }

    @Test
    void onTaskOverdueFallsBackToSystemWhenNoAssignee() {
        listener.onTaskOverdue(new TaskOverdueEvent(12L, "Orphan" , LocalDate.now().minusDays(1), null));

        verify(notificationService).store(
                eq(NotificationType.TASK_OVERDUE),
                eq(NotificationService.DEFAULT_RECIPIENT),
                contains("Orphan"),
                eq(12L));
    }

    @Test
    void doesNothingWithoutEvents() {
        verifyNoInteractions(notificationService);
    }
}
