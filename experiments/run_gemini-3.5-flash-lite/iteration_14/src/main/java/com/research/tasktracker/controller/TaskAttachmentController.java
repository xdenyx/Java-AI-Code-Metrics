package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskAttachmentDto;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.service.TaskAttachmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class TaskAttachmentController {

    private final TaskAttachmentService attachmentService;

    public TaskAttachmentController(TaskAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<List<TaskAttachmentDto>> getAttachmentsByTaskId(@PathVariable Long taskId) {
        try {
            List<TaskAttachmentDto> attachments = attachmentService.getAttachmentsByTaskId(taskId).stream()
                    .map(TaskAttachmentDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(attachments);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<?> addAttachment(@PathVariable Long taskId, @Valid @RequestBody TaskAttachmentDto attachmentDto) {
        try {
            TaskAttachment created = attachmentService.addAttachment(
                    taskId,
                    attachmentDto.getFilename(),
                    attachmentDto.getFileSize(),
                    attachmentDto.getMimeType(),
                    attachmentDto.getChecksum()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(TaskAttachmentDto.fromEntity(created));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @DeleteMapping("/attachments/{attachmentId}")
    public ResponseEntity<?> deleteAttachment(@PathVariable Long attachmentId) {
        try {
            attachmentService.deleteAttachment(attachmentId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}
