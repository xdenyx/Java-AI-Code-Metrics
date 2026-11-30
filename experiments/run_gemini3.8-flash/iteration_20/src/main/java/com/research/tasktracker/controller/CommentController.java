package com.research.tasktracker.controller;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.service.CommentService;
import com.research.tasktracker.service.RateLimiterService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class CommentController {

    private final CommentService commentService;
    private final RateLimiterService rateLimiterService;

    public CommentController(CommentService commentService, RateLimiterService rateLimiterService) {
        this.commentService = commentService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/api/tasks/{taskId}/comments")
    public ResponseEntity<CommentResponse> createComment(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody CommentRequest request) {
        rateLimiterService.checkCommentCreationLimit(getCurrentPrincipal());
        CommentResponse created = commentService.createComment(taskId, request);
        return new ResponseEntity<CommentResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/tasks/{taskId}/comments")
    public ResponseEntity<List<CommentResponse>> getCommentsByTaskId(
            @PathVariable("taskId") Long taskId) {
        List<CommentResponse> comments = commentService.getCommentsByTaskId(taskId);
        return ResponseEntity.ok(comments);
    }

    @GetMapping({"/api/tasks/{taskId}/comments/{commentId}", "/api/comments/{commentId}"})
    public ResponseEntity<CommentResponse> getCommentById(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("commentId") Long commentId) {
        CommentResponse comment = commentService.getCommentById(taskId, commentId);
        return ResponseEntity.ok(comment);
    }

    @PutMapping({"/api/tasks/{taskId}/comments/{commentId}", "/api/comments/{commentId}"})
    public ResponseEntity<CommentResponse> updateComment(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("commentId") Long commentId,
            @Valid @RequestBody CommentRequest request) {
        CommentResponse updated = commentService.updateComment(taskId, commentId, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping({"/api/tasks/{taskId}/comments/{commentId}", "/api/comments/{commentId}"})
    public ResponseEntity<CommentResponse> patchComment(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("commentId") Long commentId,
            @Valid @RequestBody CommentRequest request) {
        CommentResponse updated = commentService.updateComment(taskId, commentId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/tasks/{taskId}/comments/{commentId}", "/api/comments/{commentId}"})
    public ResponseEntity<Void> deleteComment(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("commentId") Long commentId) {
        commentService.deleteComment(taskId, commentId);
        return ResponseEntity.noContent().build();
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "anonymous";
    }
}
