package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskCommentRequest;
import com.research.tasktracker.dto.TaskCommentResponse;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.TaskCommentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/{taskId}/comments")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class TaskCommentController {

    private final TaskCommentService taskCommentService;
    private final RateLimiterService rateLimiterService;

    public TaskCommentController(TaskCommentService taskCommentService, RateLimiterService rateLimiterService) {
        this.taskCommentService = taskCommentService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping
    public ResponseEntity<TaskCommentResponse> addComment(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskCommentRequest request,
            Authentication authentication) {
        String authorEmail = authentication != null ? authentication.getName() : null;
        rateLimiterService.checkCommentCreationLimit(authorEmail);
        TaskCommentResponse created = taskCommentService.addComment(taskId, request, authorEmail);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<TaskCommentResponse>> getCommentsByTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskCommentService.getCommentsByTaskId(taskId));
    }

    @GetMapping("/{commentId}")
    public ResponseEntity<TaskCommentResponse> getCommentById(
            @PathVariable Long taskId,
            @PathVariable Long commentId) {
        return ResponseEntity.ok(taskCommentService.getCommentById(taskId, commentId));
    }

    @PutMapping("/{commentId}")
    public ResponseEntity<TaskCommentResponse> updateComment(
            @PathVariable Long taskId,
            @PathVariable Long commentId,
            @Valid @RequestBody TaskCommentRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(taskCommentService.updateComment(taskId, commentId, request, requesterEmail));
    }

    @PatchMapping("/{commentId}")
    public ResponseEntity<TaskCommentResponse> patchComment(
            @PathVariable Long taskId,
            @PathVariable Long commentId,
            @Valid @RequestBody TaskCommentRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(taskCommentService.updateComment(taskId, commentId, request, requesterEmail));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long taskId,
            @PathVariable Long commentId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        taskCommentService.deleteComment(taskId, commentId, requesterEmail, isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}