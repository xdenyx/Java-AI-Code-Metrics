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
import com.research.tasktracker.util.MentionParser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class CommentService {

    private final TaskCommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final NotificationService notificationService;

    private RateLimiterService rateLimiterService;

    public CommentService(TaskCommentRepository commentRepository,
                          TaskRepository taskRepository,
                          NotificationService notificationService) {
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.notificationService = notificationService;
    }

    @Autowired(required = false)
    public void setRateLimiterService(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    private void checkCommentRateLimit() {
        if (rateLimiterService == null) {
            return;
        }
        rateLimiterService.checkCommentCreation(currentUser());
    }

    public CommentResponse create(Long taskId, CommentRequest request) {
        checkCommentRateLimit();
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        String author = requireAuthenticatedUser();
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthorEmail(author);
        comment.setContent(request.getContent());
        comment.setCreatedAt(LocalDateTime.now());
        comment.setUpdatedAt(LocalDateTime.now());
        TaskComment saved = commentRepository.save(comment);
        List<String> mentions = MentionParser.extractMentions(saved.getContent());
        notifyMentions(saved, mentions);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CommentResponse findById(Long commentId) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
        return toResponse(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> findByTask(Long taskId) {
        return findByTask(taskId, false);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> findByTask(Long taskId, boolean includeDeleted) {
        taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        List<TaskComment> comments;
        if (includeDeleted) {
            requireAdmin();
            comments = commentRepository.findByTaskIdIncludingDeleted(taskId);
        } else {
            comments = commentRepository.findByTaskIdOrderByCreatedAtAsc(taskId);
        }
        List<CommentResponse> responses = new ArrayList<>();
        for (TaskComment comment : comments) {
            responses.add(toResponse(comment));
        }
        return responses;
    }

    public CommentResponse update(Long commentId, CommentRequest request) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
        requireAuthor(comment);
        List<String> previousMentions = MentionParser.extractMentions(comment.getContent());
        comment.setContent(request.getContent());
        comment.setUpdatedAt(LocalDateTime.now());
        TaskComment saved = commentRepository.save(comment);
        List<String> currentMentions = MentionParser.extractMentions(saved.getContent());
        currentMentions.removeAll(previousMentions);
        notifyMentions(saved, currentMentions);
        return toResponse(saved);
    }

    public void delete(Long commentId) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
        requireAuthorOrAdmin(comment);
        commentRepository.delete(comment);
    }

    public CommentResponse restore(Long commentId) {
        requireAdmin();
        commentRepository.findByIdIncludingDeleted(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
        commentRepository.restoreById(commentId);
        TaskComment restored = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
        return toResponse(restored);
    }

    private void notifyMentions(TaskComment comment, List<String> mentions) {
        if (mentions == null || mentions.isEmpty()) {
            return;
        }
        Task task = comment.getTask();
        String taskTitle = task == null ? "unknown task" : task.getTitle();
        Long taskId = task == null ? null : task.getId();
        for (String mention : mentions) {
            String message = "You were mentioned in a comment on task '" + taskTitle + "'";
            notificationService.store(NotificationType.MENTION, mention, message, taskId);
        }
    }

    private String requireAuthenticatedUser() {
        String user = currentUser();
        if (user == null) {
            throw new ForbiddenOperationException("Authentication is required to comment");
        }
        return user;
    }

    private void requireAuthor(TaskComment comment) {
        String currentUser = currentUser();
        if (currentUser == null || !currentUser.equals(comment.getAuthorEmail())) {
            throw new ForbiddenOperationException("Only the comment author may modify this comment");
        }
    }

    private void requireAuthorOrAdmin(TaskComment comment) {
        String currentUser = currentUser();
        if (currentUser != null && currentUser.equals(comment.getAuthorEmail())) {
            return;
        }
        if (isAdmin()) {
            return;
        }
        throw new ForbiddenOperationException("Only the comment author or an admin may delete this comment");
    }

    private void requireAdmin() {
        if (!isAdmin()) {
            throw new ForbiddenOperationException("Only ADMINs may perform this operation");
        }
    }

    private String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private CommentResponse toResponse(TaskComment comment) {
        CommentResponse response = new CommentResponse();
        response.setId(comment.getId());
        if (comment.getTask() != null) {
            response.setTaskId(comment.getTask().getId());
        }
        response.setAuthorEmail(comment.getAuthorEmail());
        response.setContent(comment.getContent());
        response.setCreatedAt(comment.getCreatedAt());
        response.setUpdatedAt(comment.getUpdatedAt());
        response.setMentions(MentionParser.extractMentions(comment.getContent()));
        return response;
    }
}
