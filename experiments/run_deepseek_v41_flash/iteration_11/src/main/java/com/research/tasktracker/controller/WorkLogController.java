package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.service.WorkLogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class WorkLogController {

    private final WorkLogService workLogService;

    public WorkLogController(WorkLogService workLogService) {
        this.workLogService = workLogService;
    }

    @GetMapping("/api/tasks/{taskId}/worklogs")
    public List<WorkLogResponse> listWorkLogs(@PathVariable Long taskId) {
        return workLogService.findByTask(taskId);
    }

    @PostMapping("/api/tasks/{taskId}/worklogs")
    public ResponseEntity<WorkLogResponse> createWorkLog(@PathVariable Long taskId,
                                                         @Valid @RequestBody WorkLogRequest request) {
        WorkLogResponse created = workLogService.create(taskId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/worklogs/{id}")
    public WorkLogResponse getWorkLog(@PathVariable Long id) {
        return workLogService.findById(id);
    }

    @PutMapping("/api/worklogs/{id}")
    public WorkLogResponse updateWorkLog(@PathVariable Long id,
                                         @Valid @RequestBody WorkLogRequest request) {
        return workLogService.update(id, request);
    }

    @DeleteMapping("/api/worklogs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWorkLog(@PathVariable Long id) {
        workLogService.delete(id);
    }

    @GetMapping("/api/tasks/{taskId}/time-summary")
    public TimeSummaryResponse getTaskTimeSummary(@PathVariable Long taskId) {
        return workLogService.taskSummary(taskId);
    }

    @GetMapping("/api/projects/{projectId}/time-summary")
    public TimeSummaryResponse getProjectTimeSummary(@PathVariable Long projectId) {
        return workLogService.projectSummary(projectId);
    }
}
