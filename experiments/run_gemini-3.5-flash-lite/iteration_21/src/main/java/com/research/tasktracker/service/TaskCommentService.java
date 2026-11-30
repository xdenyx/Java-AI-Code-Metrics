package com.research.tasktracker.service;

import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TaskCommentService {

    private final TaskCommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    private static final Pattern MENTION_PATTERN = Pattern.compile("@([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");

    public TaskCommentService(TaskCommentRepository commentRepository, TaskRepository taskRepository,
                              ProjectService projectService, AuditService auditService, ApplicationEventPublisher eventPublisher) {
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    public List<TaskComment> getCommentsByTaskId(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        return commentRepository.findByTaskId(taskId);
    }

    public Optional<TaskComment> getCommentById(Long id) {
        return commentRepository.findById(id);
    }

    public TaskComment addComment(Long taskId, String content) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        String authorEmail = getCurrentUserEmail();
        TaskComment comment = new TaskComment(task, authorEmail, content);
        TaskComment saved = commentRepository.save(comment);

        auditService.log("CREATE", "TaskComment", saved.getId(), "Added comment to task " + taskId);
        processMentions(saved);

        return saved;
    }

    public TaskComment updateComment(Long commentId, String content) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + commentId));

        if (comment.getTask() != null && comment.getTask().getProject() != null) {
            validateProjectMembership(comment.getTask().getProject().getId());
        }

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (!comment.getAuthorEmail().equals(currentUser) && !isAdmin) {
            throw new SecurityException("Unauthorized to edit this comment");
        }

        comment.setContent(content);
        comment.setUpdatedAt(LocalDateTime.now());
        TaskComment updated = commentRepository.save(comment);

        auditService.log("UPDATE", "TaskComment", updated.getId(), "Updated comment " + commentId);
        processMentions(updated);

        return updated;
    }

    public void deleteComment(Long commentId) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + commentId));

        if (comment.getTask() != null && comment.getTask().getProject() != null) {
            validateProjectMembership(comment.getTask().getProject().getId());
        }

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (!comment.getAuthorEmail().equals(currentUser) && !isAdmin) {
            throw new SecurityException("Unauthorized to delete this comment");
        }

        commentRepository.delete(comment);
        auditService.log("DELETE", "TaskComment", commentId, "Deleted comment " + commentId);
    }

    private void validateProjectMembership(Long projectId) {
        if (isCurrentUserAdmin()) {
            return;
        }
        String email = getCurrentUserEmail();
        if (!projectService.isUserMemberOfProject(projectId, email)) {
            throw new SecurityException("User is not an accepted member of this project");
        }
    }

    private void processMentions(TaskComment comment) {
        if (comment.getContent() == null) {
            return;
        }
        Matcher matcher = MENTION_PATTERN.matcher(comment.getContent());
        Set<String> notified = new HashSet<>();
        while (matcher.find()) {
            String mentionedEmail = matcher.group(1);
            if (notified.add(mentionedEmail)) {
                eventPublisher.publishEvent(new TaskCommentMentionEvent(comment, mentionedEmail));
            }
        }
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
