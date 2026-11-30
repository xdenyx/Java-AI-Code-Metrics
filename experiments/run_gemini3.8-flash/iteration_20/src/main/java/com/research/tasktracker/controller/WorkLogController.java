package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.service.WorkLogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
public class WorkLogController {

    private final WorkLogService workLogService;

    public WorkLogController(WorkLogService workLogService) {
        this.workLogService = workLogService;
    }

    @PostMapping({"/api/tasks/{taskId}/work-logs", "/api/tasks/{taskId}/worklogs"})
    public ResponseEntity<WorkLogResponse> createWorkLog(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody WorkLogRequest request) {
        WorkLogResponse created = workLogService.createWorkLog(taskId, request);
        return new ResponseEntity<WorkLogResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping({"/api/tasks/{taskId}/work-logs", "/api/tasks/{taskId}/worklogs"})
    public ResponseEntity<List<WorkLogResponse>> getWorkLogsByTaskId(
            @PathVariable("taskId") Long taskId) {
        List<WorkLogResponse> workLogs = workLogService.getWorkLogsByTaskId(taskId);
        return ResponseEntity.ok(workLogs);
    }

    @GetMapping({"/api/tasks/{taskId}/work-logs/{workLogId}", "/api/tasks/{taskId}/worklogs/{workLogId}", "/api/work-logs/{workLogId}", "/api/worklogs/{workLogId}"})
    public ResponseEntity<WorkLogResponse> getWorkLogById(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("workLogId") Long workLogId) {
        WorkLogResponse response = workLogService.getWorkLogById(taskId, workLogId);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/{taskId}/work-logs/{workLogId}", "/api/tasks/{taskId}/worklogs/{workLogId}", "/api/work-logs/{workLogId}", "/api/worklogs/{workLogId}"})
    public ResponseEntity<WorkLogResponse> updateWorkLogPut(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("workLogId") Long workLogId,
            @Valid @RequestBody WorkLogRequest request) {
        WorkLogResponse updated = workLogService.updateWorkLog(taskId, workLogId, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping({"/api/tasks/{taskId}/work-logs/{workLogId}", "/api/tasks/{taskId}/worklogs/{workLogId}", "/api/work-logs/{workLogId}", "/api/worklogs/{workLogId}"})
    public ResponseEntity<WorkLogResponse> updateWorkLogPatch(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("workLogId") Long workLogId,
            @Valid @RequestBody WorkLogRequest request) {
        WorkLogResponse updated = workLogService.updateWorkLog(taskId, workLogId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/tasks/{taskId}/work-logs/{workLogId}", "/api/tasks/{taskId}/worklogs/{workLogId}", "/api/work-logs/{workLogId}", "/api/worklogs/{workLogId}"})
    public ResponseEntity<Void> deleteWorkLog(
            @PathVariable(value = "taskId", required = false) Long taskId,
            @PathVariable("workLogId") Long workLogId) {
        workLogService.deleteWorkLog(taskId, workLogId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/api/tasks/{taskId}/time-summary", "/api/tasks/{taskId}/time-tracking"})
    public ResponseEntity<TaskTimeSummaryResponse> getTaskTimeSummary(
            @PathVariable("taskId") Long taskId) {
        TaskTimeSummaryResponse summary = workLogService.getTaskTimeSummary(taskId);
        return ResponseEntity.ok(summary);
    }

    @GetMapping({"/api/projects/{projectId}/time-summary", "/api/projects/{projectId}/time-tracking"})
    public ResponseEntity<ProjectTimeSummaryResponse> getProjectTimeSummary(
            @PathVariable("projectId") Long projectId) {
        ProjectTimeSummaryResponse summary = workLogService.getProjectTimeSummary(projectId);
        return ResponseEntity.ok(summary);
    }
}
