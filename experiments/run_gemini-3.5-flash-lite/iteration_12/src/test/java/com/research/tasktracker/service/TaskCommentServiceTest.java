package com.research.tasktracker.service;

import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskCommentServiceTest {

    @Mock
    private TaskCommentRepository commentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private TaskCommentService commentService;

    @Test
    void testAddCommentWithMentionTriggerEvent() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("author@research.com", "password", java.util.Collections.emptyList())
        );

        Task task = new Task();
        task.setId(1L);
        task.setTitle(
                "Research Sprint");

        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(100L);
            return c;
        });

        TaskComment created = commentService.addComment(1L, "Hello @colleague@research.com please check this out!");

        assertNotNull(created);
        assertEquals(100L, created.getId());
        assertEquals("author@research.com", created.getAuthorEmail());

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());

        Object event = eventCaptor.getValue();
        assertTrue(event instanceof TaskCommentMentionEvent);
        assertEquals("colleague@research.com", ((TaskCommentMentionEvent) event).getMentionedEmail());

        SecurityContextHolder.clearContext();
    }

    @Test
    void testUpdateCommentUnauthorizedForbidden() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("other@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_MEMBER"))
        );

        TaskComment existing = new TaskComment();
        existing.setId(50L);
        existing.setAuthorEmail("owner@research.com");
        existing.setContent("Original");

        when(commentRepository.findById(50L)).thenReturn(Optional.of(existing));

        assertThrows(SecurityException.class, () -> {
            commentService.updateComment(50L, "Updated content");
        });

        verify(commentRepository, never()).save(any(TaskComment.class));

        SecurityContextHolder.clearContext();
    }

    @Test
    void testDeleteCommentAsAdminSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_ADMIN"))
        );

        TaskComment existing = new TaskComment();
        existing.setId(50L);
        existing.setAuthorEmail("owner@research.com");
        existing.setContent("Original");

        when(commentRepository.findById(50L)).thenReturn(Optional.of(existing));

        assertDoesNotThrow(() -> {
            commentService.deleteComment(50L);
        });

        verify(commentRepository, times(1)).delete(existing);

        SecurityContextHolder.clearContext();
    }
}
