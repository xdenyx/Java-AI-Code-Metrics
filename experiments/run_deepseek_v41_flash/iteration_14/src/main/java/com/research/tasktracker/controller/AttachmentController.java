package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.AttachmentUsageResponse;
import com.research.tasktracker.service.AttachmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping("/api/tasks/{taskId}/attachments")
    public List<AttachmentResponse> listByTask(@PathVariable Long taskId) {
        return attachmentService.findByTask(taskId);
    }

    @PostMapping("/api/tasks/{taskId}/attachments")
    public ResponseEntity<AttachmentResponse> create(@PathVariable Long taskId,
                                                     @Valid @RequestBody AttachmentRequest request) {
        AttachmentResponse created = attachmentService.create(taskId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/attachments/{id}")
    public AttachmentResponse getById(@PathVariable Long id) {
        return attachmentService.findById(id);
    }

    @DeleteMapping("/api/attachments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        attachmentService.delete(id);
    }

    @GetMapping("/api/projects/{projectId}/attachments")
    public List<AttachmentResponse> listByProject(@PathVariable Long projectId) {
        return attachmentService.findByProject(projectId);
    }

    @GetMapping("/api/projects/{projectId}/attachments/usage")
    public AttachmentUsageResponse usage(@PathVariable Long projectId) {
        return attachmentService.projectUsage(projectId);
    }
}
