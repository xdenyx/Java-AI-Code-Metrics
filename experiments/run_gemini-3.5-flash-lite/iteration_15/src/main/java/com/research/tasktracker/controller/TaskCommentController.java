package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskCommentDto;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.service.TaskCommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class TaskCommentController {

    private final TaskCommentService commentService;

    public TaskCommentController(TaskCommentService commentService) {
        this.commentService = commentService;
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
    public ResponseEntity<?> addComment(@PathVariable Long taskId, @Valid @RequestBody TaskCommentDto commentDto) {
        try {
            TaskComment created = commentService.addComment(taskId, commentDto.getContent());
            return ResponseEntity.status(HttpStatus.CREATED).body(TaskCommentDto.fromEntity(created));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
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
