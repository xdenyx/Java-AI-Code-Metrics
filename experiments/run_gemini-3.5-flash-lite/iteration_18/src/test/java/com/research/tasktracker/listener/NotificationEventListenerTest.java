package com.research.tasktracker.listener;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationEventListener listener;

    @Test
    void testHandleTaskAssignedEvent() {
        Task task = new Task();
        task.setTitle("Research Paper Review");
        TaskAssignedEvent event = new TaskAssignedEvent(task, "researcher@research.com");

        listener.handleTaskAssignedEvent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(captor.capture());

        Notification saved = captor.getValue();
        assertEquals("researcher@research.com", saved.getRecipientEmail());
        assertEquals("You have been assigned to task: Research Paper Review", saved.getMessage());
    }

    @Test
    void testHandleTaskOverdueEvent() {
        Task task = new Task();
        task.setTitle("Grant Proposal");
        task.setAssigneeEmail("applicant@research.com");
        TaskOverdueEvent event = new TaskOverdueEvent(task);

        listener.handleTaskOverdueEvent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(captor.capture());

        Notification saved = captor.getValue();
        assertEquals("applicant@research.com", saved.getRecipientEmail());
        assertEquals("Task is overdue: Grant Proposal", saved.getMessage());
    }
}
