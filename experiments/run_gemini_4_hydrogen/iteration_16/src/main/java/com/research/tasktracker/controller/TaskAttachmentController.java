package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ProjectStorageSummaryResponse;
import com.research.tasktracker.dto.TaskAttachmentRequest;
import com.research.tasktracker.dto.TaskAttachmentResponse;
import com.research.tasktracker.service.TaskAttachmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class TaskAttachmentController {

    private final TaskAttachmentService taskAttachmentService;

    public TaskAttachmentController(TaskAttachmentService taskAttachmentService) {
        this.taskAttachmentService = taskAttachmentService;
    }

    @PostMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<TaskAttachmentResponse> addAttachment(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskAttachmentRequest request,
            Authentication authentication) {
        String uploader = authentication != null ? authentication.getName() : null;
        TaskAttachmentResponse created = taskAttachmentService.addAttachment(taskId, request, uploader);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<List<TaskAttachmentResponse>> getAttachmentsByTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskAttachmentService.getAttachmentsByTaskId(taskId));
    }

    @GetMapping("/tasks/{taskId}/attachments/{attachmentId}")
    public ResponseEntity<TaskAttachmentResponse> getAttachmentById(
            @PathVariable Long taskId,
            @PathVariable Long attachmentId) {
        return ResponseEntity.ok(taskAttachmentService.getAttachmentById(taskId, attachmentId));
    }

    @DeleteMapping("/tasks/{taskId}/attachments/{attachmentId}")
    public ResponseEntity<Void> deleteAttachment(
            @PathVariable Long taskId,
            @PathVariable Long attachmentId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        taskAttachmentService.deleteAttachment(taskId, attachmentId, requesterEmail, isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/projects/{projectId}/attachments")
    public ResponseEntity<List<TaskAttachmentResponse>> getAttachmentsByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskAttachmentService.getAttachmentsByProjectId(projectId));
    }

    @GetMapping("/projects/{projectId}/storage-summary")
    public ResponseEntity<ProjectStorageSummaryResponse> getProjectStorageSummary(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskAttachmentService.getProjectStorageSummary(projectId));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
