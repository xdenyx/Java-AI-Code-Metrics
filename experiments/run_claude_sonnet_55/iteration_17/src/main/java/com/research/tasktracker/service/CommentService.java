package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.event.TaskMentionedEvent;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    public CommentService(CommentRepository commentRepository, TaskRepository taskRepository,
                          UserRepository userRepository, AuditService auditService,
                          ApplicationEventPublisher eventPublisher) {
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CommentResponse create(Long taskId, CommentRequest request) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + taskId));
        String author = auditService.currentPrincipal();
        Comment comment = new Comment();
        comment.setTask(task);
        comment.setAuthor(author);
        comment.setText(request.getText().trim());
        comment.setCreatedAt(LocalDateTime.now());
        Comment saved = commentRepository.save(comment);
        auditService.record("Comment", saved.getId(), "CREATE", "taskId=" + taskId);
        notifyMentions(task, saved, MentionParser.parse(saved.getText()), author);
        return toResponse(saved, taskId);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with id " + taskId);
        }
        List<CommentResponse> result = new ArrayList<>();
        for (Comment c : commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId)) {
            result.add(toResponse(c, taskId));
        }
        return result;
    }

    @Transactional
    public CommentResponse update(Long id, CommentRequest request) {
        Comment comment = getEntity(id);
        String principal = auditService.currentPrincipal();
        if (!comment.getAuthor().equals(principal)) {
            throw new ForbiddenOperationException("Only the author can edit this comment");
        }
        List<String> before = MentionParser.parse(comment.getText());
        comment.setText(request.getText().trim());
        comment.setUpdatedAt(LocalDateTime.now());
        Comment saved = commentRepository.save(comment);
        auditService.record("Comment", saved.getId(), "UPDATE", "taskId=" + saved.getTask().getId());
        List<String> added = new ArrayList<>();
        for (String name : MentionParser.parse(saved.getText())) {
            if (!before.contains(name)) {
                added.add(name);
            }
        }
        notifyMentions(saved.getTask(), saved, added, principal);
        return toResponse(saved, saved.getTask().getId());
    }

    @Transactional
    public void delete(Long id) {
        Comment comment = getEntity(id);
        String principal = auditService.currentPrincipal();
        if (!comment.getAuthor().equals(principal) && !isAdmin()) {
            throw new ForbiddenOperationException("Only the author or an admin can delete this comment");
        }
        Long taskId = comment.getTask().getId();
        commentRepository.delete(comment);
        auditService.record("Comment", id, "DELETE", "taskId=" + taskId);
    }

    private void notifyMentions(Task task, Comment comment, List<String> names, String author) {
        for (String name : names) {
            if (name.equals(author) || !userRepository.existsByUsername(name)) {
                continue;
            }
            eventPublisher.publishEvent(new TaskMentionedEvent(task.getId(), comment.getId(),
                    task.getTitle(), name, author));
        }
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority a : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Comment getEntity(Long id) {
        return commentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id " + id));
    }

    private CommentResponse toResponse(Comment c, Long taskId) {
        CommentResponse r = new CommentResponse();
        r.setId(c.getId());
        r.setTaskId(taskId);
        r.setAuthor(c.getAuthor());
        r.setText(c.getText());
        r.setMentions(MentionParser.parse(c.getText()));
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}
