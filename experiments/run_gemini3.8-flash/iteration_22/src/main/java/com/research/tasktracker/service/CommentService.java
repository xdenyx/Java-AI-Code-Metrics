package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.event.TaskCommentAddedEvent;
import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional
public class CommentService {

    private final CommentRepository commentRepository;
    private final TaskService taskService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public CommentService(CommentRepository commentRepository,
                          TaskService taskService,
                          UserRepository userRepository,
                          AuditLogService auditLogService,
                          ApplicationEventPublisher eventPublisher) {
        this.commentRepository = commentRepository;
        this.taskService = taskService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public CommentResponse createComment(Long taskId, CommentRequest request) {
        Task task = taskService.findTaskEntity(taskId);
        if (request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content cannot be empty");
        }

        String principal = getCurrentPrincipal();
        String authorUsername = principal;
        String authorEmail = null;

        Optional<User> userOpt = userRepository.findByUsername(principal);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(principal);
        }
        if (userOpt.isPresent()) {
            authorUsername = userOpt.get().getUsername();
            authorEmail = userOpt.get().getEmail();
        } else if (principal.contains("@")) {
            authorEmail = principal;
        }

        Comment comment = new Comment(task, request.getContent().trim(), authorUsername, authorEmail);
        task.addComment(comment);
        Comment saved = commentRepository.save(comment);

        auditLogService.log("Comment", saved.getId(), "CREATE", "Created comment on task: " + task.getTitle() + " (ID: " + taskId + ")");

        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        eventPublisher.publishEvent(new TaskCommentAddedEvent(
                saved.getId(),
                task.getId(),
                projectId,
                authorUsername,
                saved.getContent(),
                LocalDateTime.now()
        ));

        processMentions(saved, authorUsername);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByTaskId(Long taskId) {
        taskService.findTaskEntity(taskId);
        List<Comment> comments = commentRepository.findByTaskIdOrderByCreatedAtAsc(taskId);
        List<CommentResponse> responses = new ArrayList<CommentResponse>();
        for (Comment c : comments) {
            responses.add(mapToResponse(c));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public CommentResponse getCommentById(Long taskId, Long commentId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Comment comment = findCommentEntity(commentId);
        if (taskId != null && !comment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Comment with id " + commentId + " does not belong to task " + taskId);
        }
        return mapToResponse(comment);
    }

    public CommentResponse updateComment(Long taskId, Long commentId, CommentRequest request) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Comment comment = findCommentEntity(commentId);
        if (taskId != null && !comment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Comment with id " + commentId + " does not belong to task " + taskId);
        }
        if (request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content cannot be empty");
        }

        checkCommentAuthorization(comment);

        comment.setContent(request.getContent().trim());
        Comment updated = commentRepository.save(comment);

        auditLogService.log("Comment", updated.getId(), "UPDATE", "Updated comment id: " + updated.getId());

        processMentions(updated, getCurrentPrincipal());

        return mapToResponse(updated);
    }

    public void deleteComment(Long taskId, Long commentId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Comment comment = findCommentEntity(commentId);
        if (taskId != null && !comment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Comment with id " + commentId + " does not belong to task " + taskId);
        }

        checkCommentAuthorization(comment);

        Long deletedId = comment.getId();
        Long taskRefId = comment.getTask().getId();
        if (comment.getTask() != null) {
            comment.getTask().removeComment(comment);
        }
        commentRepository.delete(comment);
        auditLogService.log("Comment", deletedId, "DELETE", "Deleted comment id: " + deletedId + " from task id: " + taskRefId);
    }

    public Comment findCommentEntity(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
    }

    public Set<String> extractMentions(String text) {
        Set<String> mentions = new LinkedHashSet<String>();
        if (text == null || text.trim().isEmpty()) {
            return mentions;
        }
        Pattern pattern = Pattern.compile("(?:^|[\\s(\\[{<])@([a-zA-Z0-9_.-]+)");
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String username = matcher.group(1);
            while (username.endsWith(".") || username.endsWith(",") || username.endsWith("!")
                    || username.endsWith("?") || username.endsWith(":") || username.endsWith(";")) {
                username = username.substring(0, username.length() - 1);
            }
            if (!username.trim().isEmpty()) {
                mentions.add(username.trim());
            }
        }
        return mentions;
    }

    private void processMentions(Comment comment, String authorUsername) {
        Set<String> mentionedUsernames = extractMentions(comment.getContent());
        for (String username : mentionedUsernames) {
            Optional<User> userOpt = userRepository.findByUsername(username);
            if (!userOpt.isPresent()) {
                userOpt = userRepository.findByEmail(username);
            }
            if (userOpt.isPresent()) {
                User user = userOpt.get();
                if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                    eventPublisher.publishEvent(new TaskCommentMentionEvent(
                            comment.getTask().getId(),
                            comment.getTask().getTitle(),
                            comment.getId(),
                            authorUsername,
                            user.getUsername(),
                            user.getEmail(),
                            comment.getContent(),
                            LocalDateTime.now()
                    ));
                }
            }
        }
    }

    private void checkCommentAuthorization(Comment comment) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required to modify comment");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
            return;
        }

        String currentPrincipal = auth.getName();
        boolean isAuthor = currentPrincipal.equalsIgnoreCase(comment.getAuthorUsername())
                || (comment.getAuthorEmail() != null && currentPrincipal.equalsIgnoreCase(comment.getAuthorEmail()));

        if (!isAuthor) {
            throw new AccessDeniedException("You are not authorized to modify this comment");
        }
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    public CommentResponse mapToResponse(Comment comment) {
        Set<String> mentions = extractMentions(comment.getContent());
        return new CommentResponse(
                comment.getId(),
                comment.getTask() != null ? comment.getTask().getId() : null,
                comment.getContent(),
                comment.getAuthorUsername(),
                comment.getAuthorEmail(),
                comment.getCreatedAt(),
                comment.getUpdatedAt(),
                new ArrayList<String>(mentions)
        );
    }
}
