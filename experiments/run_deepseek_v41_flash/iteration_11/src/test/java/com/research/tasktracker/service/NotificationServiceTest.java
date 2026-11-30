package com.research.tasktracker.service;

import com.research.tasktracker.dto.NotificationResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void storePersistsNotification() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification n = invocation.getArgument(0);
            n.setId(1L);
            return n;
        });

        NotificationResponse response = notificationService.store(
                NotificationType.TASK_ASSIGNED, "dev@example.com", "Assigned", 42L);

        assertEquals(1L, response.getId());
        assertEquals(NotificationType.TASK_ASSIGNED, response.getType());
        assertEquals("dev@example.com", response.getRecipient());
        assertEquals("Assigned", response.getMessage());
        assertEquals(42L, response.getTaskId());
        assertFalse(response.isRead());

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("dev@example.com", captor.getValue().getRecipient());
    }

    @Test
    void storeDefaultsMissingRecipientToSystem() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.store(
                NotificationType.TASK_OVERDUE, null, "Overdue", 1L);

        assertEquals(NotificationService.DEFAULT_RECIPIENT, response.getRecipient());
    }

    @Test
    void findWithoutFiltersReturnsAll() {
        when(notificationRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(Arrays.asList(notification(1L), notification(2L)));

        List<NotificationResponse> responses = notificationService.find(null, null);

        assertEquals(2, responses.size());
    }

    @Test
    void findWithRecipientOnlyQueriesByRecipient() {
        when(notificationRepository.findByRecipientOrderByCreatedAtDesc("dev@example.com"))
                .thenReturn(Arrays.asList(notification(3L)));

        List<NotificationResponse> responses = notificationService.find("dev@example.com", null);

        assertEquals(1, responses.size());
        assertEquals(3L, responses.get(0).getId());
    }

    @Test
    void findWithTypeOnlyQueriesByType() {
        when(notificationRepository.findByTypeOrderByCreatedAtDesc(NotificationType.TASK_OVERDUE))
                .thenReturn(Arrays.asList(notification(4L)));

        List<NotificationResponse> responses = notificationService.find(null, NotificationType.TASK_OVERDUE);

        assertEquals(1, responses.size());
    }

    @Test
    void findWithRecipientAndTypeQueriesCombined() {
        when(notificationRepository.findByRecipientAndTypeOrderByCreatedAtDesc(
                "dev@example.com", NotificationType.TASK_ASSIGNED))
                .thenReturn(Arrays.asList(notification(5L)));

        List<NotificationResponse> responses = notificationService.find("dev@example.com", NotificationType.TASK_ASSIGNED);

        assertEquals(1, responses.size());
        assertEquals(5L, responses.get(0).getId());
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(notificationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.findById(99L));
    }

    @Test
    void findByIdReturnsMappedResponse() {
        when(notificationRepository.findById(7L)).thenReturn(Optional.of(notification(7L)));

        NotificationResponse response = notificationService.findById(7L);

        assertEquals(7L, response.getId());
        assertNotNull(response.getCreatedAt());
    }

    private Notification notification(Long id) {
        Notification n = new Notification(NotificationType.TASK_ASSIGNED, "user@example.com", "msg", id);
        n.setId(id);
        n.setCreatedAt(LocalDateTime.now());
        return n;
    }
}
