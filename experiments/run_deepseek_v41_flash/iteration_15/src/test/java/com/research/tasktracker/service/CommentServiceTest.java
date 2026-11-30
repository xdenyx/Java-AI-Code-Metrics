package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private TaskCommentRepository commentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CommentService commentService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String email, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authority)));
    }

    private Task task(Long id, String title) {
        Task task = new Task();
        task.setId(id);
        task.setTitle(title);
        return task;
    }

    @Test
    void createStoresCommentWithAuthorFromSecurityContext() {
        authenticate("author@example.com", "ROLE_MEMBER");
        Task task = task(1L, "Task A");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> {
            TaskComment c = invocation.getArgument(0);
            c.setId(10L);
            return c;
        });

        CommentResponse response = commentService.create(1L, new CommentRequest("Nice work"));

        assertEquals(10L, response.getId());
        assertEquals("author@example.com", response.getAuthorEmail());
        assertEquals("Nice work", response.getContent());
        assertEquals(1L, response.getTaskId());
        assertTrue(response.getMentions().isEmpty());
        verifyNoInteractions(notificationService);
    }

    @Test
    void createWithMentionsPublishesNotifications() {
        authenticate("author@example.com", "ROLE_MEMBER");
        Task task = task(2L, "Sprint task");
        when(taskRepository.findById(2L)).thenReturn(Optional.of(task));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> {
            TaskComment c = invocation.getArgument(0);
            c.setId(20L);
            return c;
        });

        CommentResponse response = commentService.create(2L,
                new CommentRequest("Hey @john and @jane please review"));

        assertEquals(List.of("john", "jane"), response.getMentions());
        verify(notificationService).store(eq(NotificationType.MENTION), eq("john"), contains("Sprint task"), eq(2L));
        verify(notificationService).store(eq(NotificationType.MENTION), eq("jane"), contains("Sprint task"), eq(2L));
        verify(notificationService, times(2)).store(any(), any(), any(), any());
    }

    @Test
    void createWithDuplicateMentionsPublishesSingleNotification() {
        authenticate("author@example.com", "ROLE_MEMBER");
        Task task = task(3L, "Task B");
        when(taskRepository.findById(3L)).thenReturn(Optional.of(task));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> {
            TaskComment c = invocation.getArgument(0);
            c.setId(30L);
            return c;
        });

        commentService.create(3L, new CommentRequest("@john @john @john"));

        verify(notificationService, times(1)).store(eq(NotificationType.MENTION), eq("john"), any(), any());
    }

    @Test
    void createThrowsWhenTaskMissing() {
        authenticate("author@example.com", "ROLE_MEMBER");
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> commentService.create(99L, new CommentRequest("Hello")));
    }

    @Test
    void createWithoutAuthenticationThrowsForbidden() {
        Task task = task(8L, "Task G");
        when(taskRepository.findById(8L)).thenReturn(Optional.of(task));

        assertThrows(ForbiddenOperationException.class,
                () -> commentService.create(8L, new CommentRequest("hi")));
    }

    @Test
    void updateByAuthorSucceeds() {
        authenticate("author@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(40L);
        comment.setAuthorEmail("author@example.com");
        comment.setContent("original");
        comment.setTask(task(4L, "Task C"));
        when(commentRepository.findById(40L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommentResponse response = commentService.update(40L, new CommentRequest("updated"));

        assertEquals("updated", response.getContent());
    }

    @Test
    void updateByOtherUserThrowsForbidden() {
        authenticate("other@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(41L);
        comment.setAuthorEmail("author@example.com");
        comment.setContent("original");
        when(commentRepository.findById(41L)).thenReturn(Optional.of(comment));

        assertThrows(ForbiddenOperationException.class,
                () -> commentService.update(41L, new CommentRequest("hacked")));
        verify(commentRepository, never()).save(any(TaskComment.class));
    }

    @Test
    void updateOnlyNotifiesNewMentions() {
        authenticate("author@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(42L);
        comment.setAuthorEmail("author@example.com");
        comment.setContent("Hello @alice");
        comment.setTask(task(5L, "Task D"));
        when(commentRepository.findById(42L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        commentService.update(42L, new CommentRequest("Hello @alice and @bob"));

        verify(notificationService, times(1)).store(eq(NotificationType.MENTION), eq("bob"), any(), any());
        verify(notificationService, never()).store(eq(NotificationType.MENTION), eq("alice"), any(), any());
    }

    @Test
    void updateWithNoNewMentionsDoesNotNotify() {
        authenticate("author@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(43L);
        comment.setAuthorEmail("author@example.com");
        comment.setContent("Hello @alice");
        comment.setTask(task(6L, "Task E"));
        when(commentRepository.findById(43L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        commentService.update(43L, new CommentRequest("New content @alice again"));

        verifyNoInteractions(notificationService);
    }

    @Test
    void deleteByAuthorSucceeds() {
        authenticate("author@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(44L);
        comment.setAuthorEmail("author@example.com");
        when(commentRepository.findById(44L)).thenReturn(Optional.of(comment));

        commentService.delete(44L);

        verify(commentRepository).delete(comment);
    }

    @Test
    void deleteByOtherUserThrowsForbidden() {
        authenticate("other@example.com", "ROLE_MEMBER");
        TaskComment comment = new TaskComment();
        comment.setId(45L);
        comment.setAuthorEmail("author@example.com");
        when(commentRepository.findById(45L)).thenReturn(Optional.of(comment));

        assertThrows(ForbiddenOperationException.class, () -> commentService.delete(45L));
        verify(commentRepository, never()).delete(any(TaskComment.class));
    }

    @Test
    void deleteByAdminSucceeds() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        TaskComment comment = new TaskComment();
        comment.setId(46L);
        comment.setAuthorEmail("author@example.com");
        when(commentRepository.findById(46L)).thenReturn(Optional.of(comment));

        commentService.delete(46L);

        verify(commentRepository).delete(comment);
    }

    @Test
    void deleteUnknownCommentThrows() {
        when(commentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> commentService.delete(999L));
    }

    @Test
    void findByTaskReturnsMappedResponses() {
        Task task = task(7L, "Task F");
        when(taskRepository.findById(7L)).thenReturn(Optional.of(task));
        TaskComment comment = new TaskComment();
        comment.setId(60L);
        comment.setAuthorEmail("a@example.com");
        comment.setContent("hi @x");
        comment.setTask(task);
        when(commentRepository.findByTaskIdOrderByCreatedAtAsc(7L)).thenReturn(List.of(comment));

        List<CommentResponse> responses = commentService.findByTask(7L);

        assertEquals(1, responses.size());
        assertEquals(List.of("x"), responses.get(0).getMentions());
    }

    @Test
    void findByTaskUnknownThrows() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> commentService.findByTask(999L));
    }
}
