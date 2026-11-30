package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.TaskCommentDto;
import com.research.tasktracker.model.IdempotentRequest;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.service.IdempotencyService;
import com.research.tasktracker.service.RateLimitService;
import com.research.tasktracker.service.TaskCommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class TaskCommentController {

    private final TaskCommentService commentService;
    private final RateLimitService rateLimitService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public TaskCommentController(TaskCommentService commentService, RateLimitService rateLimitService, IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.commentService = commentService;
        this.rateLimitService = rateLimitService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/tasks/{taskId}/comments")
    public ResponseEntity<List<TaskCommentDto>> getCommentsByTaskId(@PathVariable Long taskId) {
        try {
            List<TaskCommentDto> comments = commentService.getCommentsByTaskId(taskId).stream()
                    .map(TaskCommentDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(comments);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/tasks/{taskId}/comments")
    public ResponseEntity<?> addComment(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskCommentDto commentDto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        try {
            Optional<IdempotentRequest> cached = idempotencyService.getCachedResponse(idempotencyKey);
            if (cached.isPresent()) {
                TaskCommentDto cachedDto = objectMapper.readValue(cached.get().getResponseJson(), TaskCommentDto.class);
                return ResponseEntity.status(cached.get().getResponseStatus()).body(cachedDto);
            }

            rateLimitService.checkRateLimit();

            TaskComment created = commentService.addComment(taskId, commentDto.getContent());
            TaskCommentDto responseDto = TaskCommentDto.fromEntity(created);

            idempotencyService.saveResponse(idempotencyKey, objectMapper.writeValueAsString(responseDto), HttpStatus.CREATED.value());

            return ResponseEntity.status(HttpStatus.CREATED).body(responseDto);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
        }
    }

    @PutMapping("/comments/{commentId}")
    public ResponseEntity<?> updateComment(@PathVariable Long commentId, @Valid @RequestBody TaskCommentDto commentDto) {
        try {
            TaskComment updated = commentService.updateComment(commentId, commentDto.getContent());
            return ResponseEntity.ok(TaskCommentDto.fromEntity(updated));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<?> deleteComment(@PathVariable Long commentId) {
        try {
            commentService.deleteComment(commentId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}
