package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.service.WorkLogService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class WorkLogController {

    private final WorkLogService workLogService;

    public WorkLogController(WorkLogService workLogService) {
        this.workLogService = workLogService;
    }

    @PostMapping("/tasks/{taskId}/work-logs")
    public ResponseEntity<WorkLogResponse> addWorkLog(
            @PathVariable Long taskId,
            @Valid @RequestBody WorkLogRequest request,
            Authentication authentication) {
        String authorEmail = authentication != null ? authentication.getName() : null;
        WorkLogResponse created = workLogService.addWorkLog(taskId, request, authorEmail);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/tasks/{taskId}/work-logs")
    public ResponseEntity<List<WorkLogResponse>> getWorkLogsByTask(
            @PathVariable Long taskId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(workLogService.getWorkLogsByTaskId(taskId, from, to));
    }

    @GetMapping("/tasks/{taskId}/work-logs/{workLogId}")
    public ResponseEntity<WorkLogResponse> getWorkLogById(
            @PathVariable Long taskId,
            @PathVariable Long workLogId) {
        return ResponseEntity.ok(workLogService.getWorkLogById(taskId, workLogId));
    }

    @PutMapping("/tasks/{taskId}/work-logs/{workLogId}")
    public ResponseEntity<WorkLogResponse> updateWorkLog(
            @PathVariable Long taskId,
            @PathVariable Long workLogId,
            @Valid @RequestBody WorkLogRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(workLogService.updateWorkLog(taskId, workLogId, request, requesterEmail));
    }

    @PatchMapping("/tasks/{taskId}/work-logs/{workLogId}")
    public ResponseEntity<WorkLogResponse> patchWorkLog(
            @PathVariable Long taskId,
            @PathVariable Long workLogId,
            @Valid @RequestBody WorkLogRequest request,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(workLogService.updateWorkLog(taskId, workLogId, request, requesterEmail));
    }

    @DeleteMapping("/tasks/{taskId}/work-logs/{workLogId}")
    public ResponseEntity<Void> deleteWorkLog(
            @PathVariable Long taskId,
            @PathVariable Long workLogId,
            Authentication authentication) {
        String requesterEmail = authentication != null ? authentication.getName() : null;
        workLogService.deleteWorkLog(taskId, workLogId, requesterEmail, isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tasks/{taskId}/time-summary")
    public ResponseEntity<TaskTimeSummaryResponse> getTaskTimeSummary(@PathVariable Long taskId) {
        return ResponseEntity.ok(workLogService.getTaskTimeSummary(taskId));
    }

    @GetMapping("/projects/{projectId}/work-logs")
    public ResponseEntity<List<WorkLogResponse>> getWorkLogsByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(workLogService.getWorkLogsByProjectId(projectId));
    }

    @GetMapping("/projects/{projectId}/time-summary")
    public ResponseEntity<ProjectTimeSummaryResponse> getProjectTimeSummary(@PathVariable Long projectId) {
        return ResponseEntity.ok(workLogService.getProjectTimeSummary(projectId));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
