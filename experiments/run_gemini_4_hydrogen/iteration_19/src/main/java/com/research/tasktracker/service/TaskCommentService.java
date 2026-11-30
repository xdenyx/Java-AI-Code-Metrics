package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskCommentResponse;
import com.research.tasktracker.event.TaskCommentMentionedEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskCommentService {

    private static final Pattern MENTION_PATTERN = Pattern.compile(
            "(?<![A-Za-z0-9._%+-])@([A-Za-z0-9_-]+(?:\\.[A-Za-z0-9_-]+)*(?:@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)?)"
    );

    private final TaskCommentRepository taskCommentRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired
    public TaskCommentService(
            TaskCommentRepository taskCommentRepository,
            TaskRepository taskRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this.taskCommentRepository = taskCommentRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public TaskCommentResponse addComment(Long taskId, TaskCommentRequest request, String authorEmail) {
        if (authorEmail == null || authorEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Author email is required");
        }
        if (request == null || request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content is required");
        }

        Task task = findTaskById(taskId);
        String normalizedAuthorEmail = authorEmail.trim();
        String authorName = resolveAuthorName(normalizedAuthorEmail);
        String content = request.getContent().trim();
        List<String> mentionedEmails = resolveMentionedEmails(content);

        TaskComment comment = new TaskComment(task, normalizedAuthorEmail, authorName, content, mentionedEmails);
        TaskComment saved = taskCommentRepository.save(comment);

        if (auditLogService != null) {
            auditLogService.record(
                    "TaskComment",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Added comment on taskId=" + task.getId() + " by '" + saved.getAuthorEmail() + "'"
            );
        }

        publishMentionEvents(task, saved, mentionedEmails);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskCommentResponse> getCommentsByTaskId(Long taskId) {
        findTaskById(taskId);
        List<TaskComment> comments = taskCommentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId);
        List<TaskCommentResponse> responses = new ArrayList<>();
        for (TaskComment comment : comments) {
            responses.add(mapToResponse(comment));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public TaskCommentResponse getCommentById(Long taskId, Long commentId) {
        findTaskById(taskId);
        TaskComment comment = findCommentByIdAndTaskId(commentId, taskId);
        return mapToResponse(comment);
    }

    public TaskCommentResponse updateComment(Long taskId, Long commentId, TaskCommentRequest request, String requesterEmail) {
        if (request == null || request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new IllegalArgumentException("Comment content is required");
        }
        Task task = findTaskById(taskId);
        TaskComment comment = findCommentByIdAndTaskId(commentId, taskId);

        if (requesterEmail == null || !comment.getAuthorEmail().equalsIgnoreCase(requesterEmail.trim())) {
            throw new AccessDeniedException("Only the comment author can edit this comment");
        }

        Set<String> previousMentions = new HashSet<>();
        if (comment.getMentionedEmails() != null) {
            for (String email : comment.getMentionedEmails()) {
                if (email != null) {
                    previousMentions.add(email.trim().toLowerCase());
                }
            }
        }

        String updatedContent = request.getContent().trim();
        List<String> updatedMentions = resolveMentionedEmails(updatedContent);

        comment.setContent(updatedContent);
        comment.setMentionedEmails(updatedMentions);
        comment.setUpdatedAt(LocalDateTime.now());
        TaskComment saved = taskCommentRepository.save(comment);

        if (auditLogService != null) {
            auditLogService.record(
                    "TaskComment",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Updated comment id=" + saved.getId() + " on taskId=" + task.getId()
            );
        }

        List<String> newMentions = new ArrayList<>();
        for (String email : updatedMentions) {
            if (!previousMentions.contains(email.trim().toLowerCase())) {
                newMentions.add(email);
            }
        }
        publishMentionEvents(task, saved, newMentions);
        return mapToResponse(saved);
    }

    public void deleteComment(Long taskId, Long commentId, String requesterEmail, boolean isAdmin) {
        Task task = findTaskById(taskId);
        TaskComment comment = findCommentByIdAndTaskId(commentId, taskId);

        if (!isAdmin && (requesterEmail == null || !comment.getAuthorEmail().equalsIgnoreCase(requesterEmail.trim()))) {
            throw new AccessDeniedException("Access denied");
        }

        taskCommentRepository.delete(comment);

        if (auditLogService != null) {
            auditLogService.record(
                    "TaskComment",
                    commentId,
                    AuditAction.DELETE,
                    "Deleted comment id=" + commentId + " on taskId=" + task.getId()
            );
        }
    }

    public List<String> extractMentionTokens(String content) {
        if (content == null || content.trim().isEmpty()) {
            return Collections.emptyList();
        }
        Matcher matcher = MENTION_PATTERN.matcher(content);
        Set<String> tokens = new LinkedHashSet<>();
        while (matcher.find()) {
            String token = matcher.group(1);
            if (token != null && !token.trim().isEmpty()) {
                tokens.add(token.trim());
            }
        }
        return new ArrayList<>(tokens);
    }

    public List<String> resolveMentionedEmails(String content) {
        List<String> tokens = extractMentionTokens(content);
        if (tokens.isEmpty()) {
            return Collections.emptyList();
        }
        List<User> allUsers = userRepository.findAll();
        if (allUsers == null || allUsers.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> resolvedEmails = new LinkedHashSet<>();
        Set<String> seenLower = new HashSet<>();
        for (String token : tokens) {
            List<User> matchedUsers = findMatchingUsers(token, allUsers);
            for (User user : matchedUsers) {
                if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                    String normalized = user.getEmail().trim();
                    if (seenLower.add(normalized.toLowerCase())) {
                        resolvedEmails.add(normalized);
                    }
                }
            }
        }
        return new ArrayList<>(resolvedEmails);
    }

    private List<User> findMatchingUsers(String token, List<User> users) {
        if (token.contains("@")) {
            List<User> exactEmailMatches = new ArrayList<>();
            for (User user : users) {
                if (user.getEmail() != null && user.getEmail().trim().equalsIgnoreCase(token)) {
                    exactEmailMatches.add(user);
                }
            }
            return exactEmailMatches;
        }

        List<User> localPartMatches = new ArrayList<>();
        for (User user : users) {
            String localPart = extractEmailLocalPart(user.getEmail());
            if (localPart != null && localPart.equalsIgnoreCase(token)) {
                localPartMatches.add(user);
            }
        }
        if (!localPartMatches.isEmpty()) {
            return localPartMatches;
        }

        List<User> exactNameMatches = new ArrayList<>();
        for (User user : users) {
            if (user.getName() != null && user.getName().trim().equalsIgnoreCase(token)) {
                exactNameMatches.add(user);
            }
        }
        if (!exactNameMatches.isEmpty()) {
            return exactNameMatches;
        }

        List<User> normalizedNameMatches = new ArrayList<>();
        for (User user : users) {
            if (matchesNormalizedName(user.getName(), token)) {
                normalizedNameMatches.add(user);
            }
        }
        return normalizedNameMatches;
    }

    private String extractEmailLocalPart(String email) {
        if (email == null) {
            return null;
        }
        int atIdx = email.indexOf('@');
        if (atIdx <= 0) {
            return null;
        }
        return email.substring(0, atIdx).trim();
    }

    private boolean matchesNormalizedName(String name, String token) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        String trimmed = name.trim();
        String dotJoined = trimmed.replaceAll("\\s+", ".");
        String underscoreJoined = trimmed.replaceAll("\\s+", "_");
        String hyphenJoined = trimmed.replaceAll("\\s+", "-");
        String compact = trimmed.replaceAll("\\s+", "");
        return dotJoined.equalsIgnoreCase(token)
                || underscoreJoined.equalsIgnoreCase(token)
                || hyphenJoined.equalsIgnoreCase(token)
                || compact.equalsIgnoreCase(token);
    }

    private void publishMentionEvents(Task task, TaskComment comment, List<String> mentionedEmails) {
        if (eventPublisher == null || mentionedEmails == null || mentionedEmails.isEmpty()) {
            return;
        }
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        for (String mentionedEmail : mentionedEmails) {
            eventPublisher.publishEvent((Object) new TaskCommentMentionedEvent(
                    this,
                    task.getId(),
                    projectId,
                    task.getTitle(),
                    comment.getId(),
                    comment.getAuthorEmail(),
                    mentionedEmail,
                    comment.getContent(),
                    LocalDateTime.now()
            ));
        }
    }

    private String resolveAuthorName(String authorEmail) {
        return userRepository.findByEmailIgnoreCase(authorEmail)
                .map(User::getName)
                .filter(name -> name != null && !name.trim().isEmpty())
                .orElse(authorEmail);
    }

    private Task findTaskById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private TaskComment findCommentByIdAndTaskId(Long commentId, Long taskId) {
        return taskCommentRepository.findByIdAndTaskId(commentId, taskId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comment not found with id: " + commentId + " for task id: " + taskId));
    }

    private TaskCommentResponse mapToResponse(TaskComment comment) {
        Long taskId = comment.getTask() != null ? comment.getTask().getId() : null;
        Long projectId = (comment.getTask() != null && comment.getTask().getProject() != null)
                ? comment.getTask().getProject().getId()
                : null;
        return new TaskCommentResponse(
                comment.getId(),
                taskId,
                projectId,
                comment.getAuthorEmail(),
                comment.getAuthorName(),
                comment.getContent(),
                comment.getMentionedEmails(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }
}
