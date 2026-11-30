package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class CommentServiceTest {

    @Autowired
    private CommentService commentService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AuthService authService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EmailDispatchSimulationService emailDispatchService;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() {
        emailDispatchService.clear();
        notificationRepository.deleteAll();

        ProjectResponse project = projectService.createProject(new ProjectRequest("Comment Service Project", "Testing comments"));
        this.projectId = project.getId();

        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Commentable Task", "Desc", TaskStatus.TODO, null, null));
        this.taskId = task.getId();

        try {
            authService.register(new RegisterRequest("alice_user", "alice@testcorp.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("bob_user", "bob@testcorp.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testCreateCommentSuccess() {
        CommentRequest request = new CommentRequest("Initial comment without mentions");
        CommentResponse response = commentService.createComment(taskId, request);

        assertNotNull(response.getId());
        assertEquals(taskId, response.getTaskId());
        assertEquals("Initial comment without mentions", response.getContent());
        assertEquals("alice_user", response.getAuthorUsername());
        assertEquals("alice@testcorp.com", response.getAuthorEmail());
        assertNotNull(response.getCreatedAt());
    }

    @Test
    @WithMockUser(username = "author_user", roles = {"MEMBER"})
    public void testMentionsParsedAndNotificationDispatched() {
        CommentRequest request = new CommentRequest("Hey @alice_user and @bob_user, please take a look at this.");
        CommentResponse response = commentService.createComment(taskId, request);

        assertEquals(2, response.getMentionedUsernames().size());
        assertTrue(response.getMentionedUsernames().contains("alice_user"));
        assertTrue(response.getMentionedUsernames().contains("bob_user"));

        List<Notification> aliceNotifs = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("alice@testcorp.com");
        assertEquals(1, aliceNotifs.size());
        assertEquals("COMMENT_MENTION", aliceNotifs.get(0).getType());
        assertEquals(taskId, aliceNotifs.get(0).getRelatedTaskId());

        List<Notification> bobNotifs = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("bob@testcorp.com");
        assertEquals(1, bobNotifs.size());
        assertEquals("COMMENT_MENTION", bobNotifs.get(0).getType());

        List<EmailDispatchSimulationService.DispatchedEmail> aliceEmails = emailDispatchService.getDispatchedEmailsForRecipient("alice@testcorp.com");
        assertEquals(1, aliceEmails.size());
        assertTrue(aliceEmails.get(0).getSubject().contains("Mentioned in Task Comment"));
    }

    @Test
    @WithMockUser(username = "author_user", roles = {"MEMBER"})
    public void testMentionNonExistentUserDoesNotThrowException() {
        CommentRequest request = new CommentRequest("Checking with @unknown_user_99");
        CommentResponse response = commentService.createComment(taskId, request);

        assertNotNull(response.getId());
        assertEquals(1, response.getMentionedUsernames().size());
        assertEquals("unknown_user_99", response.getMentionedUsernames().get(0));
        assertEquals(0, notificationRepository.count());
    }

    @Test
    @WithMockUser(username = "author_user", roles = {"MEMBER"})
    public void testDuplicateMentionsOnlyTriggerSingleNotification() {
        CommentRequest request = new CommentRequest("@alice_user please review, @alice_user again");
        CommentResponse response = commentService.createComment(taskId, request);

        assertEquals(1, response.getMentionedUsernames().size());
        List<Notification> aliceNotifs = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("alice@testcorp.com");
        assertEquals(1, aliceNotifs.size());
    }

    @Test
    @WithMockUser(username = "author_user", roles = {"MEMBER"})
    public void testEmailAddressesAreNotParsedAsMentions() {
        CommentRequest request = new CommentRequest("Send documents to info@testcorp.com and contact@example.com");
        CommentResponse response = commentService.createComment(taskId, request);

        assertTrue(response.getMentionedUsernames().isEmpty());
        assertEquals(0, notificationRepository.count());
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testUpdateCommentByAuthorSucceeds() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("Original text"));

        CommentResponse updated = commentService.updateComment(taskId, created.getId(), new CommentRequest("Updated text with @bob_user"));
        assertEquals("Updated text with @bob_user", updated.getContent());
        assertEquals(1, updated.getMentionedUsernames().size());

        List<Notification> bobNotifs = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc("bob@testcorp.com");
        assertEquals(1, bobNotifs.size());
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testUpdateCommentByDifferentMemberThrowsAccessDenied() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("Alice original"));

        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "bob_user", "password", List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_MEMBER"))
                )
        );

        assertThrows(AccessDeniedException.class, () -> {
            commentService.updateComment(taskId, created.getId(), new CommentRequest("Bob tampering"));
        });
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testUpdateCommentByAdminSucceeds() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("Alice original"));

        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "admin@example.com", "password", List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        CommentResponse updated = commentService.updateComment(taskId, created.getId(), new CommentRequest("Admin moderated"));
        assertEquals("Admin moderated", updated.getContent());
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testDeleteCommentByAuthorSucceeds() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("To be deleted"));
        commentService.deleteComment(taskId, created.getId());

        assertThrows(ResourceNotFoundException.class, () -> commentService.getCommentById(taskId, created.getId()));
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testDeleteCommentByDifferentMemberThrowsAccessDenied() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("Alice comment"));

        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "bob_user", "password", List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_MEMBER"))
                )
        );

        assertThrows(AccessDeniedException.class, () -> commentService.deleteComment(taskId, created.getId()));
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testDeleteCommentByAdminSucceeds() {
        CommentResponse created = commentService.createComment(taskId, new CommentRequest("Alice comment to delete"));

        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "admin@example.com", "password", List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        commentService.deleteComment(taskId, created.getId());
        assertThrows(ResourceNotFoundException.class, () -> commentService.getCommentById(taskId, created.getId()));
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testCreateCommentEmptyContentThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> {
            commentService.createComment(taskId, new CommentRequest("   "));
        });
    }

    @Test
    @WithMockUser(username = "alice_user", roles = {"MEMBER"})
    public void testCreateCommentNonExistentTaskThrowsResourceNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> {
            commentService.createComment(999999L, new CommentRequest("Valid text"));
        });
    }
}
