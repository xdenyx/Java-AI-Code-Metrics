package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskCommentResponse;
import com.research.tasktracker.event.TaskCommentMentionedEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskCommentServiceTest {

    @Mock
    private TaskCommentRepository taskCommentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private TaskCommentService taskCommentService;

    private Project project;
    private Task task;
    private User alice;
    private User bob;
    private User carol;

    @BeforeEach
    void setUp() {
        taskCommentService = new TaskCommentService(
                taskCommentRepository,
                taskRepository,
                userRepository,
                auditLogService,
                eventPublisher
        );
        project = new Project("Tracker", "Desc");
        project.setId(1L);
        task = new Task(project, "Implement Mentions", "Details", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(3), "alice@team.com");
        task.setId(10L);

        alice = new User("Alice", "alice@team.com", "pw", Role.MEMBER);
        alice.setId(100L);
        bob = new User("Bob", "bob@team.com", "pw", Role.MEMBER);
        bob.setId(101L);
        carol = new User("Carol Jones", "cjones@team.com", "pw", Role.ADMIN);
        carol.setId(102L);
    }

    @Test
    void addComment_shouldParseMentionsSaveRecordAuditAndPublishEvents() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(userRepository.findByEmailIgnoreCase("alice@team.com")).thenReturn(Optional.of(alice));
        when(userRepository.findAll()).thenReturn(Arrays.asList(alice, bob, carol));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(invocation -> {
            TaskComment saved = invocation.getArgument(0);
            saved.setId(50L);
            saved.setCreatedAt(LocalDateTime.now());
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });

        TaskCommentResponse response = taskCommentService.addComment(
                10L,
                new TaskCommentRequest("Hey @bob and @carol.jones, please review @bob! Also mail support@example.com or @unknown."),
                "alice@team.com"
        );

        assertNotNull(response);
        assertEquals(50L, response.getId());
        assertEquals(10L, response.getTaskId());
        assertEquals(1L, response.getProjectId());
        assertEquals("alice@team.com", response.getAuthorEmail());
        assertEquals("Alice", response.getAuthorName());
        assertEquals(Arrays.asList("bob@team.com", "cjones@team.com"), response.getMentionedEmails());

        verify(auditLogService).record(eq("TaskComment"), eq(50L), eq(AuditAction.CREATE), contains("taskId=10"));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());
        List<Object> events = eventCaptor.getAllValues();
        assertTrue(events.get(0) instanceof TaskCommentMentionedEvent);
        assertEquals("bob@team.com", ((TaskCommentMentionedEvent) events.get(0)).getMentionedUserEmail());
        assertEquals("cjones@team.com", ((TaskCommentMentionedEvent) events.get(1)).getMentionedUserEmail());
    }

    @Test
    void extractMentionTokens_shouldHandlePunctuationAndIgnoreRegularEmails() {
        List<String> tokens = taskCommentService.extractMentionTokens(
                "@alice, check (@bob.dev) and @carol@team.com. Ignore foo@bar.com and @alice!"
        );

        assertEquals(Arrays.asList("alice", "bob.dev", "carol@team.com"), tokens);
    }

    @Test
    void addComment_whenTaskMissing_shouldThrowResourceNotFound() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskCommentService.addComment(
                999L, new TaskCommentRequest("Hello @bob"), "alice@team.com"
        ));
        verify(taskCommentRepository, never()).save(any(TaskComment.class));
    }

    @Test
    void updateComment_byAuthor_shouldOnlyNotifyNewlyMentionedUsers() {
        TaskComment existing = new TaskComment(
                task, "alice@team.com", "Alice", "Initial @bob", Collections.singletonList("bob@team.com")
        );
        existing.setId(55L);
        existing.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        existing.setUpdatedAt(LocalDateTime.now().minusMinutes(5));

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskCommentRepository.findByIdAndTaskId(55L, 10L)).thenReturn(Optional.of(existing));
        when(userRepository.findAll()).thenReturn(Arrays.asList(alice, bob, carol));
        when(taskCommentRepository.save(existing)).thenReturn(existing);

        TaskCommentResponse updated = taskCommentService.updateComment(
                10L, 55L, new TaskCommentRequest("Updated @bob and @cjones@team.com"), "ALICE@TEAM.COM"
        );

        assertEquals("Updated @bob and @cjones@team.com", updated.getContent());
        assertEquals(Arrays.asList("bob@team.com", "cjones@team.com"), updated.getMentionedEmails());
        verify(auditLogService).record(eq("TaskComment"), eq(55L), eq(AuditAction.UPDATE), contains("Updated comment"));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        TaskCommentMentionedEvent event = (TaskCommentMentionedEvent) eventCaptor.getValue();
        assertEquals("cjones@team.com", event.getMentionedUserEmail());
    }

    @Test
    void updateComment_byNonAuthor_shouldThrowAccessDenied() {
        TaskComment existing = new TaskComment(
                task, "alice@team.com", "Alice", "Hello", Collections.emptyList()
        );
        existing.setId(55L);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskCommentRepository.findByIdAndTaskId(55L, 10L)).thenReturn(Optional.of(existing));

        assertThrows(AccessDeniedException.class, () -> taskCommentService.updateComment(
                10L, 55L, new TaskCommentRequest("Tampered"), "bob@team.com"
        ));
        verify(taskCommentRepository, never()).save(any(TaskComment.class));
    }

    @Test
    void deleteComment_byAuthorOrAdmin_shouldDeleteAndRecordAudit() {
        TaskComment existing = new TaskComment(
                task, "alice@team.com", "Alice", "Remove me", Collections.emptyList()
        );
        existing.setId(77L);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskCommentRepository.findByIdAndTaskId(77L, 10L)).thenReturn(Optional.of(existing));

        taskCommentService.deleteComment(10L, 77L, "carol@team.com", true);

        verify(taskCommentRepository).delete(existing);
        verify(auditLogService).record(eq("TaskComment"), eq(77L), eq(AuditAction.DELETE), contains("Deleted comment"));
    }

    @Test
    void deleteComment_byNonAuthorMember_shouldThrowAccessDenied() {
        TaskComment existing = new TaskComment(
                task, "alice@team.com", "Alice", "Protected", Collections.emptyList()
        );
        existing.setId(77L);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskCommentRepository.findByIdAndTaskId(77L, 10L)).thenReturn(Optional.of(existing));

        assertThrows(AccessDeniedException.class, () -> taskCommentService.deleteComment(
                10L, 77L, "bob@team.com", false
        ));
        verify(taskCommentRepository, never()).delete(any(TaskComment.class));
    }

    @Test
    void getCommentById_whenCommentNotOnTask_shouldThrowResourceNotFound() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskCommentRepository.findByIdAndTaskId(88L, 10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskCommentService.getCommentById(10L, 88L));
    }
}
