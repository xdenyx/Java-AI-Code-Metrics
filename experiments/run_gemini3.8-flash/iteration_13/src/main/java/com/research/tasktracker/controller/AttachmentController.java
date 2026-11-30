package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.ProjectStorageQuotaResponse;
import com.research.tasktracker.service.AttachmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping("/api/tasks/{taskId}/attachments")
    public ResponseEntity<AttachmentResponse> addAttachment(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody AttachmentRequest request) {
        AttachmentResponse created = attachmentService.addAttachment(taskId, request);
        return new ResponseEntity<AttachmentResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/tasks/{taskId}/attachments")
    public ResponseEntity<List<AttachmentResponse>> getAttachmentsByTaskId(
            @PathVariable("taskId") Long taskId) {
        List<AttachmentResponse> attachments = attachmentService.getAttachmentsByTaskId(taskId);
        return ResponseEntity.ok(attachments);
    }

    @GetMapping({"/api/tasks/{taskId}/attachments/{attachmentId}", "/api/attachments/{attachmentId}"})
    public ResponseEntity<AttachmentResponse> getAttachmentById(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("attachmentId") Long attachmentId) {
        AttachmentResponse response = attachmentService.getAttachmentById(taskId, attachmentId);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/{taskId}/attachments/{attachmentId}", "/api/attachments/{attachmentId}"})
    public ResponseEntity<AttachmentResponse> updateAttachment(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("attachmentId") Long attachmentId,
            @Valid @RequestBody AttachmentRequest request) {
        AttachmentResponse updated = attachmentService.updateAttachment(taskId, attachmentId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/tasks/{taskId}/attachments/{attachmentId}", "/api/attachments/{attachmentId}"})
    public ResponseEntity<Void> deleteAttachment(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("attachmentId") Long attachmentId) {
        attachmentService.deleteAttachment(taskId, attachmentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/api/projects/{projectId}/storage-quota", "/api/projects/{projectId}/attachments/quota", "/api/projects/{projectId}/storage"})
    public ResponseEntity<ProjectStorageQuotaResponse> getProjectStorageQuota(
            @PathVariable("projectId") Long projectId) {
        ProjectStorageQuotaResponse quota = attachmentService.getProjectStorageQuota(projectId);
        return ResponseEntity.ok(quota);
    }
}
